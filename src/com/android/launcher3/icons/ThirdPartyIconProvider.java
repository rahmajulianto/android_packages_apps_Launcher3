package com.android.launcher3.icons;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.graphics.drawable.Drawable;

import com.android.launcher3.icons.BaseIconFactory;
import com.android.launcher3.util.ComponentKey;

import com.android.launcher3.icons.pack.IconResolver;

import static com.android.launcher3.icons.BaseIconFactory.CONFIG_HINT_NO_WRAP;

@SuppressWarnings("unused")
public class ThirdPartyIconProvider extends RoundIconProvider {
    private final Context mContext;

    public ThirdPartyIconProvider(Context context) {
        super(context);
        mContext = context;
    }


    @SuppressLint("WrongConstant")
    @Override
    public Drawable getIcon(LauncherActivityInfo launcherActivityInfo, int iconDpi, boolean flattenDrawable) {
        ComponentKey key = new ComponentKey(
                launcherActivityInfo.getComponentName(), launcherActivityInfo.getUser());

        IconResolver.DefaultDrawableProvider fallback =
                () -> super.getIcon(launcherActivityInfo, iconDpi, flattenDrawable);
        Drawable icon = ThirdPartyIconUtils.getByKey(mContext, key, iconDpi, fallback);
        if (icon == null) {
            return fallback.get();
        }
        icon.setChangingConfigurations(icon.getChangingConfigurations() | CONFIG_HINT_NO_WRAP);
        return icon;
    }

    /** Own artwork for the system apps, drawn on a 100 x 100 grid. Null for every other app. */
    public static Drawable iosIcon(Context context, String pkg) {
        int kind;
        switch (pkg) {
            case "com.android.dialer": kind = 0; break;
            case "com.android.messaging": kind = 1; break;
            case "com.android.gallery3d": kind = 2; break;
            case "com.android.settings": kind = 3; break;
            case "com.android.deskclock": kind = 4; break;
            case "com.google.android.calculator":
            case "com.android.calculator2": kind = 5; break;
            case "com.android.contacts": kind = 6; break;
            case "com.android.documentsui": kind = 7; break;
            case "org.lineageos.snap":
            case "com.android.camera2": kind = 8; break;
            default: return null;
        }
        int side = 288;
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(side, side,
                android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(bitmap);
        c.scale(side / 100f, side / 100f);
        drawIos(c, kind, new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG));
        android.graphics.drawable.BitmapDrawable icon =
                new android.graphics.drawable.BitmapDrawable(context.getResources(), bitmap);
        icon.setChangingConfigurations(CONFIG_HINT_NO_WRAP);
        return icon;
    }

    private static void fill(android.graphics.Canvas c, android.graphics.Paint p, int top,
            int bottom) {
        p.setShader(new android.graphics.LinearGradient(0, 0, 0, 100, top, bottom,
                android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 100, 100, p);
        p.setShader(null);
    }

    private static void drawIos(android.graphics.Canvas c, int kind, android.graphics.Paint p) {
        final android.graphics.Paint.Style stroke = android.graphics.Paint.Style.STROKE;
        final android.graphics.Paint.Style solid = android.graphics.Paint.Style.FILL;
        switch (kind) {
            case 0:
            case 1:
                fill(c, p, 0xff5ff777, 0xff0abf28);
                p.setShader(new android.graphics.LinearGradient(0, 16, 0, 86, 0xffffffff,
                        0xffe2fbe6, android.graphics.Shader.TileMode.CLAMP));
                c.drawPath(android.util.PathParser.createPathFromPathData(kind == 0
                        ? "M25,16 Q31,13 34,19 L42,34 Q44,38 40,41 L35,45 Q34,48 44,57 Q55,67 58,65 L63,59 Q66,56 70,58 L83,65 Q87,67 84,74 C80,85 70,87 59,82 C40,74 22,55 16,36 Q11,23 25,16 Z"
                        : "M50,19 C70,19 86,31 86,48 C86,66 69,78 47,76 Q34,82 24,80 Q31,76 32,71 C21,66 14,58 14,48 C14,31 30,19 50,19 Z"), p);
                p.setShader(null);
                break;
            case 2:
                fill(c, p, 0xffffffff, 0xfff6f6f8);
                int[] petals = {0xFFFF8200, 0xFFFFC400, 0xFF8FD400, 0xFF12C77A,
                        0xFF1796F5, 0xFF8D7FD6, 0xFFFA6CB0, 0xFFFF4A55};
                for (int color : petals) {
                    p.setColor(color);
                    p.setAlpha(214);
                    c.drawRoundRect(39.5f, 10, 60.5f, 46, 10.5f, 10.5f, p);
                    c.rotate(45, 50, 50);
                }
                p.setAlpha(255);
                break;
            case 3:
                fill(c, p, 0xffa3a3ab, 0xff76767e);
                p.setStyle(stroke);
                p.setColor(0xfff4f4f6);
                for (int i = 0; i < 48; i++) {
                    p.setStrokeWidth(2.6f);
                    c.drawLine(50, 10.5f, 50, 16, p);
                    c.rotate(7.5f, 50, 50);
                }
                p.setStrokeWidth(4.6f);
                c.drawCircle(50, 50, 32.5f, p);
                p.setColor(0x66404048);
                p.setStrokeWidth(8f);
                c.drawCircle(50, 50, 22, p);
                p.setColor(0xfff4f4f6);
                p.setStrokeWidth(3.6f);
                for (int i = 0; i < 3; i++) {
                    c.drawLine(50, 54, 50, 82, p);
                    c.rotate(120, 50, 50);
                }
                p.setStrokeWidth(3f);
                c.drawCircle(50, 50, 4.2f, p);
                p.setStyle(solid);
                break;
            case 4:
                fill(c, p, 0xff1c1c1e, 0xff000000);
                p.setColor(0xffffffff);
                c.drawCircle(50, 50, 41, p);
                p.setColor(0xff1c1c1e);
                p.setTextAlign(android.graphics.Paint.Align.CENTER);
                p.setTextSize(11.5f);
                p.setFakeBoldText(true);
                for (int i = 1; i <= 12; i++) {
                    double at = Math.PI * i / 6;
                    c.drawText(String.valueOf(i), 50 + 33 * (float) Math.sin(at),
                            54 - 33 * (float) Math.cos(at), p);
                }
                p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                p.setStrokeWidth(3.6f);
                c.drawLine(50, 50, 33, 40, p);
                c.drawLine(50, 50, 70, 30, p);
                p.setColor(0xffff9500);
                p.setStrokeWidth(1.3f);
                c.drawLine(47, 41, 62, 80, p);
                c.drawCircle(50, 50, 2.4f, p);
                break;
            case 5:
                fill(c, p, 0xff3a3a3d, 0xff1b1b1d);
                p.setColor(0xffd8d8dc);
                c.drawRoundRect(17, 14, 83, 29, 5, 5, p);
                for (int y = 0; y < 4; y++) {
                    for (int x = 0; x < 4; x++) {
                        p.setColor(x == 3 ? 0xffff9f0a : y == 0 ? 0xffa5a5a9 : 0xff6c6c70);
                        c.drawCircle(24 + x * 17.3f, 41 + y * 15.2f, 6.3f, p);
                    }
                }
                break;
            case 6:
                fill(c, p, 0xfff4f4f6, 0xffd9d9de);
                int[] tabs = {0xff9a9aa0, 0xff34c759, 0xff0a84ff, 0xffff9f0a};
                for (int i = 0; i < 4; i++) {
                    p.setColor(tabs[i]);
                    c.drawRect(91, 12 + i * 20, 100, 28 + i * 20, p);
                }
                p.setColor(0xff8e8e93);
                c.drawCircle(47, 38, 16.5f, p);
                c.save();
                c.clipRect(0, 0, 100, 84);
                c.drawOval(16, 59, 78, 117, p);
                c.restore();
                break;
            case 7:
                fill(c, p, 0xffffffff, 0xfff1f4f9);
                p.setColor(0xff1a86f0);
                c.drawPath(android.util.PathParser.createPathFromPathData(
                        "M19,24 L38,24 Q41,24 43,27 L46,31 L81,31 Q87,31 87,37 L87,70 Q87,77 80,77 L20,77 Q13,77 13,70 L13,30 Q13,24 19,24 Z"), p);
                p.setShader(new android.graphics.LinearGradient(0, 40, 0, 77, 0xff6cc4ff,
                        0xff2f9bf7, android.graphics.Shader.TileMode.CLAMP));
                c.drawRoundRect(13, 40, 87, 77, 7, 7, p);
                p.setShader(null);
                break;
            default:
                fill(c, p, 0xffe4e4e7, 0xffb9b9be);
                p.setColor(0xff2a2a2e);
                c.drawCircle(50, 50, 38, p);
                p.setShader(new android.graphics.RadialGradient(50, 50, 35,
                        new int[] {0xff3b4f86, 0xff141a33, 0xff05060c},
                        new float[] {0f, 0.55f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                c.drawCircle(50, 50, 35, p);
                p.setShader(new android.graphics.RadialGradient(50, 36, 17, 0xe6d5e6ff,
                        0x00a9c8ff, android.graphics.Shader.TileMode.CLAMP));
                c.drawOval(33, 24, 67, 47, p);
                p.setShader(new android.graphics.RadialGradient(50, 68, 13, 0x997fb0ff,
                        0x007fb0ff, android.graphics.Shader.TileMode.CLAMP));
                c.drawOval(37, 59, 63, 77, p);
                p.setShader(null);
                break;
        }
    }
}
