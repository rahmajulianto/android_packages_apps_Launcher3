package com.android.launcher3.icons;

import static android.graphics.Paint.DITHER_FLAG;
import static android.graphics.Paint.FILTER_BITMAP_FLAG;

import static com.android.launcher3.icons.ShadowGenerator.BLUR_FACTOR;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PaintFlagsDrawFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.PorterDuff;
import android.graphics.Path;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Process;
import android.os.UserHandle;

import androidx.annotation.NonNull;

/**
 * This class will be moved to androidx library. There shouldn't be any dependency outside
 * this package.
 */
public class BaseIconFactory implements AutoCloseable {

    public static final int CONFIG_HINT_NO_WRAP = 0x1000000;

    private static final String TAG = "BaseIconFactory";
    private static final int DEFAULT_WRAPPER_BACKGROUND = Color.WHITE;
    static final boolean ATLEAST_OREO = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O;
    static final boolean ATLEAST_P = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P;

    public static final String KEY_PREF_LEGACY_ICON_MASK = "pref_legacy_icon_mask";
    public static final String SHARED_PREFERENCES_KEY = "com.android.launcher3.prefs";

    private static final float ICON_BADGE_SCALE = 0.444f;

    private final Rect mOldBounds = new Rect();
    protected final Context mContext;
    private final Canvas mCanvas;
    private final PackageManager mPm;
    private final ColorExtractor mColorExtractor;
    private boolean mDisableColorExtractor;

    protected final int mFillResIconDpi;
    protected final int mIconBitmapSize;

    private IconNormalizer mNormalizer;
    private ShadowGenerator mShadowGenerator;
    private final boolean mShapeDetection;

    private Drawable mWrapperIcon;
    private int mWrapperBackgroundColor = DEFAULT_WRAPPER_BACKGROUND;

    protected BaseIconFactory(Context context, int fillResIconDpi, int iconBitmapSize,
            boolean shapeDetection) {
        mContext = context.getApplicationContext();
        mShapeDetection = shapeDetection;
        mFillResIconDpi = fillResIconDpi;
        mIconBitmapSize = iconBitmapSize;

        mPm = mContext.getPackageManager();
        mColorExtractor = new ColorExtractor();

        mCanvas = new Canvas();
        mCanvas.setDrawFilter(new PaintFlagsDrawFilter(DITHER_FLAG, FILTER_BITMAP_FLAG));
        clear();
    }

    protected BaseIconFactory(Context context, int fillResIconDpi, int iconBitmapSize) {
        this(context, fillResIconDpi, iconBitmapSize, false);
    }

    protected void clear() {
        mWrapperBackgroundColor = DEFAULT_WRAPPER_BACKGROUND;
        mDisableColorExtractor = false;
    }

    public ShadowGenerator getShadowGenerator() {
        if (mShadowGenerator == null) {
            mShadowGenerator = new ShadowGenerator(mIconBitmapSize);
        }
        return mShadowGenerator;
    }

    public IconNormalizer getNormalizer() {
        if (mNormalizer == null) {
            mNormalizer = new IconNormalizer(mContext, mIconBitmapSize, mShapeDetection);
        }
        return mNormalizer;
    }

    @SuppressWarnings("deprecation")
    public BitmapInfo createIconBitmap(Intent.ShortcutIconResource iconRes) {
        try {
            Resources resources = mPm.getResourcesForApplication(iconRes.packageName);
            if (resources != null) {
                final int id = resources.getIdentifier(iconRes.resourceName, null, null);
                // do not stamp old legacy shortcuts as the app may have already forgotten about it
                return createBadgedIconBitmap(
                        resources.getDrawableForDensity(id, mFillResIconDpi),
                        Process.myUserHandle() /* only available on primary user */,
                        false /* do not apply legacy treatment */);
            }
        } catch (Exception e) {
            // Icon not found.
        }
        return null;
    }

    public BitmapInfo createIconBitmap(Bitmap icon) {
        if (mIconBitmapSize != icon.getWidth() || mIconBitmapSize != icon.getHeight()) {
            icon = createIconBitmap(new BitmapDrawable(mContext.getResources(), icon), 1f);
        }

        return BitmapInfo.fromBitmap(icon, mDisableColorExtractor ? null : mColorExtractor);
    }

    public BitmapInfo createBadgedIconBitmap(Drawable icon, UserHandle user,
            boolean shrinkNonAdaptiveIcons) {
        return createBadgedIconBitmap(icon, user, shrinkNonAdaptiveIcons, false, null);
    }

    public BitmapInfo createBadgedIconBitmap(Drawable icon, UserHandle user,
            int iconAppTargetSdk) {
        return createBadgedIconBitmap(icon, user, iconAppTargetSdk, false);
    }

    public BitmapInfo createBadgedIconBitmap(Drawable icon, UserHandle user,
            int iconAppTargetSdk, boolean isInstantApp) {
        return createBadgedIconBitmap(icon, user, iconAppTargetSdk, isInstantApp, null);
    }

    public BitmapInfo createBadgedIconBitmap(Drawable icon, UserHandle user,
            int iconAppTargetSdk, boolean isInstantApp, float[] scale) {
        boolean shrinkNonAdaptiveIcons = ATLEAST_P ||
                (ATLEAST_OREO && iconAppTargetSdk >= Build.VERSION_CODES.O);
        return createBadgedIconBitmap(icon, user, shrinkNonAdaptiveIcons, isInstantApp, scale);
    }

    public Bitmap createScaledBitmapWithoutShadow(Drawable icon, int iconAppTargetSdk) {
        boolean shrinkNonAdaptiveIcons = ATLEAST_P ||
                (ATLEAST_OREO && iconAppTargetSdk >= Build.VERSION_CODES.O);
        return  createScaledBitmapWithoutShadow(icon, shrinkNonAdaptiveIcons);
    }

    /**
     * Creates bitmap using the source drawable and various parameters.
     * The bitmap is visually normalized with other icons and has enough spacing to add shadow.
     *
     * @param icon                      source of the icon
     * @param user                      info can be used for a badge
     * @param shrinkNonAdaptiveIcons    {@code true} if non adaptive icons should be treated
     * @param isInstantApp              info can be used for a badge
     * @param scale                     returns the scale result from normalization
     * @return a bitmap suitable for disaplaying as an icon at various system UIs.
     */
    public BitmapInfo createBadgedIconBitmap(@NonNull Drawable icon, UserHandle user,
            boolean shrinkNonAdaptiveIcons, boolean isInstantApp, float[] scale) {
        if (scale == null) {
            scale = new float[1];
        }
        icon = normalizeAndWrapToAdaptiveIcon(icon, shrinkNonAdaptiveIcons, null, scale);
        Bitmap bitmap = createIosIcon(icon);

        if (isInstantApp) {
            badgeWithDrawable(bitmap, mContext.getDrawable(R.drawable.ic_instant_app_badge));
        }
        if (user != null) {
            BitmapDrawable drawable = new FixedSizeBitmapDrawable(bitmap);
            Drawable badged = mPm.getUserBadgedIcon(drawable, user);
            if (badged instanceof BitmapDrawable) {
                bitmap = ((BitmapDrawable) badged).getBitmap();
            } else {
                bitmap = createIconBitmap(badged, 1f);
            }
        }
        return BitmapInfo.fromBitmap(bitmap, mDisableColorExtractor ? null : mColorExtractor);
    }

    public Bitmap createScaledBitmapWithoutShadow(Drawable icon, boolean shrinkNonAdaptiveIcons) {
        RectF iconBounds = new RectF();
        float[] scale = new float[1];
        icon = normalizeAndWrapToAdaptiveIcon(icon, shrinkNonAdaptiveIcons, iconBounds, scale);
        return createIosIcon(icon);
    }

    /**
     * Sets the background color used for wrapped adaptive icon
     */
    public void setWrapperBackgroundColor(int color) {
        mWrapperBackgroundColor = (Color.alpha(color) < 255) ? DEFAULT_WRAPPER_BACKGROUND : color;
    }

    /**
     * Disables the dominant color extraction for all icons loaded.
     */
    public void disableColorExtraction() {
        mDisableColorExtractor = true;
    }

    private Drawable normalizeAndWrapToAdaptiveIcon(@NonNull Drawable icon,
            boolean shrinkNonAdaptiveIcons, RectF outIconBounds, float[] outScale) {
        if (icon == null) {
            return null;
        }
        float scale = 1f;

        if (false && shrinkNonAdaptiveIcons && ATLEAST_OREO && !forceLegacyIconMask(mContext)) { // iOS 18/26: full-bleed dark squircles, zero white frame
            if (mWrapperIcon == null) {
                mWrapperIcon = mContext.getDrawable(R.drawable.adaptive_icon_drawable_wrapper)
                        .mutate();
            }
            AdaptiveIconDrawable dr = (AdaptiveIconDrawable) mWrapperIcon;
            dr.setBounds(0, 0, 1, 1);
            boolean[] outShape = new boolean[1];
            scale = getNormalizer().getScale(icon, outIconBounds, dr.getIconMask(), outShape);
            if (!(icon instanceof AdaptiveIconDrawable) && !outShape[0]
                    && (icon.getChangingConfigurations() & CONFIG_HINT_NO_WRAP) == 0) {
                FixedScaleDrawable fsd = ((FixedScaleDrawable) dr.getForeground());
                fsd.setDrawable(icon);
                fsd.setScale(scale);
                icon = dr;
                scale = getNormalizer().getScale(icon, outIconBounds, null, null);

                ((ColorDrawable) dr.getBackground()).setColor(mWrapperBackgroundColor);
            }
        } else {
            scale = getNormalizer().getScale(icon, outIconBounds, null, null);
        }

        outScale[0] = scale;
        return icon;
    }

    /**
     * Adds the {@param badge} on top of {@param target} using the badge dimensions.
     */
    public void badgeWithDrawable(Bitmap target, Drawable badge) {
        mCanvas.setBitmap(target);
        badgeWithDrawable(mCanvas, badge);
        mCanvas.setBitmap(null);
    }

    /**
     * Adds the {@param badge} on top of {@param target} using the badge dimensions.
     */
    public void badgeWithDrawable(Canvas target, Drawable badge) {
        int badgeSize = getBadgeSizeForIconSize(mIconBitmapSize);
        badge.setBounds(mIconBitmapSize - badgeSize, mIconBitmapSize - badgeSize,
                mIconBitmapSize, mIconBitmapSize);
        badge.draw(target);
    }

    /**
     * Draws an app icon the iOS way: full-bleed artwork in one continuous corner shape, without a
     * frame or shadow, and a thin light edge. Artwork without its own plate gets a white one.
     */
    private Bitmap createIosIcon(Drawable icon) {
        int size = mIconBitmapSize;
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        if (icon == null) return out;
        float pad = Math.round(size * 0.03f);
        RectF box = new RectF(pad, pad, size - pad, size - pad);
        Path shape = iosShape(box);
        Canvas c = new Canvas(out);
        c.setDrawFilter(new PaintFlagsDrawFilter(DITHER_FLAG, FILTER_BITMAP_FLAG));
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | FILTER_BITMAP_FLAG);
        Bitmap art = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas a = new Canvas(art);
        Rect old = new Rect(icon.getBounds());
        if (ATLEAST_OREO && icon instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable adaptive = (AdaptiveIconDrawable) icon;
            int extra = Math.round(box.width() * AdaptiveIconDrawable.getExtraInsetFraction());
            Rect layer = new Rect(Math.round(box.left) - extra, Math.round(box.top) - extra,
                    Math.round(box.right) + extra, Math.round(box.bottom) + extra);
            a.drawColor(Color.WHITE);
            for (Drawable part : new Drawable[] {adaptive.getBackground(),
                    adaptive.getForeground()}) {
                if (part == null) continue;
                Rect before = new Rect(part.getBounds());
                part.setBounds(layer);
                part.draw(a);
                part.setBounds(before);
            }
        } else {
            drawLegacyArt(icon, a, box, size, paint);
        }
        icon.setBounds(old);
        c.drawPath(shape, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        c.drawBitmap(art, 0, 0, paint);
        art.recycle();
        paint.setXfermode(null);
        float line = Math.max(1f, size * 0.011f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(line);
        paint.setShader(new android.graphics.LinearGradient(box.left, box.top, box.right,
                box.bottom, new int[] {0x73FFFFFF, 0x1FFFFFFF, 0x12FFFFFF, 0x52FFFFFF},
                new float[] {0f, 0.35f, 0.7f, 1f}, android.graphics.Shader.TileMode.CLAMP));
        box.inset(line / 2f, line / 2f);
        c.drawPath(iosShape(box), paint);
        return out;
    }

    private static Path iosShape(RectF box) {
        // Superellipse-like corners: the curve starts earlier than that of a round rectangle.
        float w = box.width(), r = w * 0.335f, k = r * 0.80f;
        float l = box.left, t = box.top, x = box.right, b = box.bottom;
        Path p = new Path();
        p.moveTo(l + r, t);
        p.lineTo(x - r, t);
        p.cubicTo(x - r + k, t, x, t + r - k, x, t + r);
        p.lineTo(x, b - r);
        p.cubicTo(x, b - r + k, x - r + k, b, x - r, b);
        p.lineTo(l + r, b);
        p.cubicTo(l + r - k, b, l, b - r + k, l, b - r);
        p.lineTo(l, t + r);
        p.cubicTo(l, t + r - k, l + r - k, t, l + r, t);
        p.close();
        return p;
    }

    private static void drawLegacyArt(Drawable icon, Canvas out, RectF box, int size,
            Paint paint) {
        Bitmap probe = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        int iw = Math.max(1, icon.getIntrinsicWidth()), ih = Math.max(1, icon.getIntrinsicHeight());
        float fit = Math.min(size / (float) iw, size / (float) ih);
        int w = Math.round(iw * fit), h = Math.round(ih * fit);
        icon.setBounds((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2);
        icon.draw(new Canvas(probe));
        int[] px = new int[size * size];
        probe.getPixels(px, 0, size, 0, 0, size, size);
        int left = size, top = size, right = -1, bottom = -1;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (Color.alpha(px[y * size + x]) < 200) continue;
                left = Math.min(left, x); right = Math.max(right, x);
                top = Math.min(top, y); bottom = Math.max(bottom, y);
            }
        }
        out.drawColor(Color.WHITE);
        if (right <= left || bottom <= top) {
            out.drawBitmap(probe, null, box, paint);
            probe.recycle();
            return;
        }
        int midX = (left + right) / 2, midY = (top + bottom) / 2;
        int dx = Math.max(1, (right - left) / 25), dy = Math.max(1, (bottom - top) / 25);
        int[] edge = {px[(top + dy) * size + midX], px[(bottom - dy) * size + midX],
                px[midY * size + left + dx], px[midY * size + right - dx],
                px[(top + (bottom - top) / 6) * size + left + (right - left) / 6],
                px[(bottom - (bottom - top) / 6) * size + right - (right - left) / 6]};
        boolean plate = Math.abs((right - left) - (bottom - top)) < size * 0.06f;
        int red = 0, green = 0, blue = 0;
        for (int color : edge) {
            plate &= Color.alpha(color) >= 200;
            red += Color.red(color); green += Color.green(color); blue += Color.blue(color);
        }
        Rect from = new Rect(left, top, right + 1, bottom + 1);
        if (plate) {
            // The icon brings its own plate; let that fill the shape, corners included.
            out.drawColor(Color.rgb(red / edge.length, green / edge.length, blue / edge.length));
            out.drawBitmap(probe, from, box, paint);
        } else {
            float k = 0.74f * box.width() / Math.max(from.width(), from.height());
            float hw = from.width() * k / 2f, hh = from.height() * k / 2f;
            out.drawBitmap(probe, from, new RectF(box.centerX() - hw, box.centerY() - hh,
                    box.centerX() + hw, box.centerY() + hh), paint);
        }
        probe.recycle();
    }

    private Bitmap createIconBitmap(Drawable icon, float scale) {
        return createIconBitmap(icon, scale, mIconBitmapSize);
    }

    /**
     * @param icon drawable that should be flattened to a bitmap
     * @param scale the scale to apply before drawing {@param icon} on the canvas
     */
    public Bitmap createIconBitmap(@NonNull Drawable icon, float scale, int size) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        if (icon == null) {
            return bitmap;
        }
        mCanvas.setBitmap(bitmap);
        mOldBounds.set(icon.getBounds());

        if (ATLEAST_OREO && icon instanceof AdaptiveIconDrawable) {
            int offset = Math.max((int) Math.ceil(BLUR_FACTOR * size),
                    Math.round(size * (1 - scale) / 2 ));
            icon.setBounds(offset, offset, size - offset, size - offset);
            icon.draw(mCanvas);
        } else {
            if (icon instanceof BitmapDrawable) {
                BitmapDrawable bitmapDrawable = (BitmapDrawable) icon;
                Bitmap b = bitmapDrawable.getBitmap();
                if (bitmap != null && b.getDensity() == Bitmap.DENSITY_NONE) {
                    bitmapDrawable.setTargetDensity(mContext.getResources().getDisplayMetrics());
                }
            }
            int width = size;
            int height = size;

            int intrinsicWidth = icon.getIntrinsicWidth();
            int intrinsicHeight = icon.getIntrinsicHeight();
            if (intrinsicWidth > 0 && intrinsicHeight > 0) {
                // Scale the icon proportionally to the icon dimensions
                final float ratio = (float) intrinsicWidth / intrinsicHeight;
                if (intrinsicWidth > intrinsicHeight) {
                    height = (int) (width / ratio);
                } else if (intrinsicHeight > intrinsicWidth) {
                    width = (int) (height * ratio);
                }
            }
            final int left = (size - width) / 2;
            final int top = (size - height) / 2;
            icon.setBounds(left, top, left + width, top + height);
            // Detect full-bleed opaque square icons (Phone, Messaging, Stealth GPS) on unscaled bounds
            Bitmap probe = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas pc = new Canvas(probe);
            pc.setDrawFilter(new PaintFlagsDrawFilter(DITHER_FLAG, FILTER_BITMAP_FLAG));
            icon.setBounds(0, 0, size, size);
            icon.draw(pc);
            int pOff = Math.max(2, Math.round(size * 0.03f));
            boolean opaqueSquare = false;
            try {
                int c1 = Color.alpha(probe.getPixel(pOff, pOff));
                int c2 = Color.alpha(probe.getPixel(size - 1 - pOff, pOff));
                int c3 = Color.alpha(probe.getPixel(pOff, size - 1 - pOff));
                int c4 = Color.alpha(probe.getPixel(size - 1 - pOff, size - 1 - pOff));
                opaqueSquare = (c1 >= 235 && c2 >= 235 && c3 >= 235 && c4 >= 235);
            } catch (Throwable ignored) {}

            if (opaqueSquare) {
                // Match AdaptiveIconDrawable exact box size (122x122 on 132px grid) + smooth anti-aliased iOS squircle mask
                float pad = Math.round(size * 0.072f);
                float box = size - pad * 2f;
                float r = box * 0.228f;
                Bitmap masked = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                Canvas mc = new Canvas(masked);
                mc.setDrawFilter(new PaintFlagsDrawFilter(DITHER_FLAG, FILTER_BITMAP_FLAG));
                Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG | FILTER_BITMAP_FLAG);
                Path sq = new Path();
                sq.addRoundRect(new RectF(pad, pad, size - pad, size - pad), r, r, Path.Direction.CW);
                mc.drawPath(sq, mp);
                mp.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
                mc.drawBitmap(probe, new Rect(0, 0, size, size),
                        new RectF(pad, pad, size - pad, size - pad), mp);
                mCanvas.drawBitmap(masked, 0, 0, null);
                masked.recycle();
            } else {
                icon.setBounds(left, top, left + width, top + height);
                mCanvas.save();
                mCanvas.scale(scale, scale, size / 2, size / 2);
                icon.draw(mCanvas);
                mCanvas.restore();
            }
            probe.recycle();
        }
        icon.setBounds(mOldBounds);
        mCanvas.setBitmap(null);
        return bitmap;
    }

    @Override
    public void close() {
        clear();
    }

    public BitmapInfo makeDefaultIcon(UserHandle user) {
        return createBadgedIconBitmap(getFullResDefaultActivityIcon(mFillResIconDpi),
                user, Build.VERSION.SDK_INT);
    }

    public static Drawable getFullResDefaultActivityIcon(int iconDpi) {
        return Resources.getSystem().getDrawableForDensity(
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? android.R.drawable.sym_def_app_icon : android.R.mipmap.sym_def_app_icon,
                iconDpi);
    }

    /**
     * Returns the correct badge size given an icon size
     */
    public static int getBadgeSizeForIconSize(int iconSize) {
        return (int) (ICON_BADGE_SCALE * iconSize);
    }

    private static boolean forceLegacyIconMask(Context context) {
        SharedPreferences prefs = getPrefs(context.getApplicationContext());
        return prefs.getBoolean(KEY_PREF_LEGACY_ICON_MASK, false);
    }

    public static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(
                SHARED_PREFERENCES_KEY, Context.MODE_PRIVATE);
    }

    /**
     * An extension of {@link BitmapDrawable} which returns the bitmap pixel size as intrinsic size.
     * This allows the badging to be done based on the action bitmap size rather than
     * the scaled bitmap size.
     */
    private static class FixedSizeBitmapDrawable extends BitmapDrawable {

        public FixedSizeBitmapDrawable(Bitmap bitmap) {
            super(null, bitmap);
        }

        @Override
        public int getIntrinsicHeight() {
            return getBitmap().getWidth();
        }

        @Override
        public int getIntrinsicWidth() {
            return getBitmap().getWidth();
        }
    }
}
