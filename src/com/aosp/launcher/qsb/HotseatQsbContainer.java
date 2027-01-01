/*
 * Copyright (C) 2019 Paranoid Android
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.aosp.launcher.qsb;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.View.MeasureSpec;
import android.widget.FrameLayout;

import com.android.launcher3.DeviceProfile;
import com.android.launcher3.Hotseat;
import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherState;
import com.android.launcher3.LauncherStateManager;
import com.android.launcher3.InsettableFrameLayout;
import com.android.launcher3.R;
import com.android.launcher3.views.BaseDragLayer;

public class HotseatQsbContainer extends Hotseat implements LauncherStateManager.StateListener {

    private AllAppsQsbContainer mAllAppsQsb;

    private boolean mIsTransposed;
    private int mMarginBottom;
    private int mWidth;

    private final android.widget.LinearLayout suggestions;
    private final android.widget.TextView search;
    private final android.graphics.drawable.GradientDrawable dock;
    private boolean horizontal;

    private int px(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private android.graphics.drawable.GradientDrawable glass(int radius) {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x38303144, 0x28131730});
        bg.setCornerRadius(px(radius));
        bg.setStroke(Math.max(1, px(1) / 2), 0x55FFFFFF);
        return bg;
    }

    private android.graphics.drawable.Drawable dockIcon(android.content.pm.ResolveInfo info,
            android.content.pm.PackageManager pm) {
        android.graphics.drawable.Drawable own = com.android.launcher3.icons.ThirdPartyIconProvider
                .iosIcon(getContext(), info.activityInfo.packageName);
        try (com.android.launcher3.icons.LauncherIcons icons =
                com.android.launcher3.icons.LauncherIcons.obtain(getContext())) {
            return new com.android.launcher3.FastBitmapDrawable(icons.createBadgedIconBitmap(
                    own != null ? own : info.loadIcon(pm), android.os.Process.myUserHandle(),
                    true).icon);
        }
    }

    private static Intent[] dockIntents() {
        return new Intent[] {new Intent(Intent.ACTION_DIAL),
                new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:")),
                new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER),
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)};
    }

    /** Apps the dock shows by itself while the user has not put anything there. */
    public static java.util.Set<String> dockPackages(Context context) {
        java.util.Set<String> found = new java.util.LinkedHashSet<>();
        for (Intent intent : dockIntents()) {
            if (found.size() >= 4) break;
            android.content.pm.ResolveInfo info = context.getPackageManager().resolveActivity(
                    intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (info != null && !"android".equals(info.activityInfo.packageName)) {
                found.add(info.activityInfo.packageName);
            }
        }
        return found;
    }

    private int pageCount = 1;
    private float pageScroll;

    public void setPageCount(int count) {
        if (pageCount == count) return;
        pageCount = count;
        requestLayout();
        search.invalidate();
    }

    public void setPageScroll(float scroll) {
        if (pageScroll == scroll) return;
        pageScroll = scroll;
        search.invalidate();
    }

    private void drawDots(Canvas canvas, int width, int height) {
        float d = getResources().getDisplayMetrics().density;
        float gap = 13.6f * d, x = width / 2f - gap * (pageCount - 1) / 2f;
        float at = pageScroll * (pageCount - 1);
        android.graphics.Paint paint = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < pageCount; i++) {
            float on = Math.max(0f, 1f - Math.abs(at - i));
            paint.setColor(android.graphics.Color.argb(Math.round(100 + 155 * on), 255, 255, 255));
            canvas.drawCircle(x + i * gap, height / 2f, 3.5f * d, paint);
        }
    }

    private void suggestion(Intent intent) {
        android.content.pm.PackageManager pm = getContext().getPackageManager();
        android.content.pm.ResolveInfo info = pm.resolveActivity(intent,
                android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        if (info == null || "android".equals(info.activityInfo.packageName)) return;
        // A camera can export STILL_IMAGE_CAMERA without a launcher activity.
        Intent launch = android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA.equals(intent.getAction())
                ? new Intent(intent).setClassName(info.activityInfo.packageName, info.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                : pm.getLaunchIntentForPackage(info.activityInfo.packageName);
        if (launch == null) return;
        android.widget.ImageView icon = new android.widget.ImageView(getContext());
        icon.setImageDrawable(dockIcon(info, pm));
        icon.setContentDescription(info.loadLabel(pm));
        icon.setFocusable(true);
        icon.setPadding(px(13), px(13), px(13), px(13));
        icon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        icon.setOnClickListener(v -> {
            try {
                getContext().startActivity(launch);
            } catch (android.content.ActivityNotFoundException | SecurityException e) {
                suggestions.removeView(v);
            }
        });
        suggestions.addView(icon, new android.widget.LinearLayout.LayoutParams(0, -1, 1));
    }

    private void initSuggestions() {
        suggestion(new Intent(Intent.ACTION_DIAL));
        suggestion(new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:")));
        suggestion(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
        int n = suggestions.getChildCount();
        suggestion(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER));
        if (n == suggestions.getChildCount()) {
            suggestion(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY));
        }
        if (n == suggestions.getChildCount()) suggestion(new Intent(android.provider.Settings.ACTION_SETTINGS));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int width = r - l, height = b - t;
        boolean empty = getShortcutsAndWidgets().getChildCount() == 0;
        boolean show = horizontal && empty;
        if (show && suggestions.getChildCount() == 0) initSuggestions();
        suggestions.setVisibility(show ? VISIBLE : GONE);
        search.setVisibility(horizontal ? VISIBLE : GONE);
        if (!horizontal) { updateBlur(false); return; }
        int margin = width / 36;
        int bottom = height - getPaddingBottom() + px(8);
        int top = getPaddingTop() - px(12);
        dock.setBounds(margin, top, width - margin, bottom);
        suggestions.measure(MeasureSpec.makeMeasureSpec(width - 2 * margin, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(1, bottom - top), MeasureSpec.EXACTLY));
        suggestions.layout(margin, top, width - margin, bottom);
        int size = Math.min(top, px(48));
        int w = Math.min(width / 2, px(88));
        search.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY));
        search.layout((width-w)/2, (top-size)/2, (width+w)/2, (top+size)/2);
        updateBlur(hasWindowFocus());
    }



    private boolean blurApplied;

    private void updateBlur(boolean visible) {
        if (getViewRootImpl() == null) return;
        android.view.SurfaceControl surface = getViewRootImpl().getSurfaceControl();
        if (surface == null || !surface.isValid()) return;
        boolean enabled = visible && isShown() && horizontal && !dock.getBounds().isEmpty()
                && Launcher.getLauncher(getContext()).isInState(LauncherState.NORMAL)
                && android.view.CrossWindowBlurListeners.CROSS_WINDOW_BLUR_SUPPORTED
                && android.view.CrossWindowBlurListeners.getInstance().isCrossWindowBlurEnabled();
        if (!enabled && !blurApplied) return;
        float[][] regions = null;
        if (enabled) {
            int[] loc = new int[2];
            getLocationInWindow(loc);
            int x = loc[0], y = loc[1], h = px(15);
            // The reference has no panel behind the dock icons, only the search button is glass.
            regions = new float[][] {
                    {px(16), 1, x + search.getLeft() + px(4), y + search.getTop() + px(9),
                            x + search.getRight() - px(4), y + search.getBottom() - px(9), h,h,h,h}};
        }
        if (pageCount > 1) regions = null;
        try (android.view.SurfaceControl.Transaction t = new android.view.SurfaceControl.Transaction()) {
            t.setBlurRegions(surface, regions).apply();
            blurApplied = enabled;
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Launcher.getLauncher(getContext()).getStateManager().addStateListener(this);
    }

    @Override protected void onDetachedFromWindow() {
        Launcher.getLauncher(getContext()).getStateManager().removeStateListener(this);
        updateBlur(false);
        super.onDetachedFromWindow();
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        updateBlur(focus);
    }

    @Override public void onStateTransitionStart(LauncherState state) { updateBlur(false); }

    @Override public void onStateTransitionComplete(LauncherState state) {
        updateBlur(hasWindowFocus());
    }

    public HotseatQsbContainer(Context context) {
        this(context, null, 0);
    }

    public HotseatQsbContainer(Context context, AttributeSet attributeSet) {
        this(context, attributeSet, 0);
    }

    public HotseatQsbContainer(Context context, AttributeSet attributeSet, int i) {
        super(context, attributeSet, i);
        dock = glass(36);
        suggestions = new android.widget.LinearLayout(context);
        suggestions.setGravity(Gravity.CENTER);
        suggestions.setPadding(px(4), 0, px(4), 0);
        addView(suggestions, new LayoutParams(0, 0, 1, 1));
        search = new android.widget.TextView(context) {
            @Override public void draw(Canvas canvas) {
                if (pageCount > 1) drawDots(canvas, getWidth(), getHeight());
                else super.draw(canvas);
            }
        };
        search.setText(android.R.string.search_go);
        search.setTextSize(13);
        search.setTextColor(0xE8FFFFFF);
        search.setGravity(Gravity.CENTER);
        search.setBackground(new android.graphics.drawable.InsetDrawable(glass(20), px(4), px(9), px(4), px(9)));
        android.graphics.drawable.Drawable lens = context.getDrawable(R.drawable.ic_allapps_search).mutate();
        lens.setTint(0xE8FFFFFF);
        lens.setBounds(0, 0, px(16), px(16));
        search.setCompoundDrawablesRelative(lens, null, null, null);
        search.setPadding(px(12), 0, px(9), 0);
        search.setFocusable(true);
        search.setOnClickListener(v -> {
            Launcher launcher = Launcher.getLauncher(getContext());
            launcher.getStateManager().goToState(LauncherState.ALL_APPS, true, () -> {
                if (!launcher.isInState(LauncherState.ALL_APPS)) return;
                View target = launcher.getAppsView().getSearchView();
                if (target instanceof AllAppsQsbContainer) {
                    ((AllAppsQsbContainer) target).openFromHome();
                } else if (target != null) {
                    target.performClick();
                }
            });
        });
        addView(search, new LayoutParams(0, 0, 1, 1));
        mMarginBottom = getResources().getDimensionPixelSize(R.dimen.hotseat_qsb_bottom_margin);
    }

    @Override
    public void onDraw(Canvas canvas) {
        if (mIsTransposed && mAllAppsQsb != null) {
            DeviceProfile dp = mActivity.getWallpaperDeviceProfile();
            if (mWidth <= 0) {
                mWidth = mAllAppsQsb.calculateMeasuredDimension(mActivity.getWallpaperDeviceProfile(), Math.round(((float) dp.iconSizePx) * 0.92f), MeasureSpec.makeMeasureSpec(getWidth(), MeasureSpec.EXACTLY));
            }
            int marginBottom = dp.hotseatBarSizePx - dp.hotseatCellHeightPx;
            int minBottom = (((marginBottom - mMarginBottom) - dp.getInsets().bottom) / 2) + dp.getInsets().bottom + mMarginBottom;
            int save = canvas.save();
            canvas.translate(((float) (getWidth() - mWidth)) * 0.5f, (float) (getHeight() - minBottom));
            mAllAppsQsb.drawCanvas(canvas, mWidth);
            int width = mAllAppsQsb.getWidth() - mWidth;
            int childCount = mAllAppsQsb.getChildCount();
            for (int parent = 0; parent < childCount; parent++) {
                View child = mAllAppsQsb.getChildAt(parent);
                if (child.getVisibility() == 0) {
                    int absoluteGravity = Gravity.getAbsoluteGravity(((FrameLayout.LayoutParams) child.getLayoutParams()).gravity, getLayoutDirection());
                    int left = child.getLeft();
                    int top = child.getTop();
                    int gravity = absoluteGravity & 7;
                    if (gravity == 1) {
                        left -= width / 2;
                    } else if (gravity == 5) {
                        left -= width;
                    }
                    canvas.translate((float) left, (float) top);
                    child.draw(canvas);
                    canvas.translate((float) (-left), (float) (-top));
                }
            }
            canvas.restoreToCount(save);
        }
    }

    @Override
    public void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getMode(widthMeasureSpec);
        int height = MeasureSpec.getMode(heightMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);
        int paddingRight = widthSize - (getPaddingRight() + getPaddingLeft());
        int paddingBottom = heightSize - (getPaddingBottom() + getPaddingTop());
        getShortcutsAndWidgets().setRotation(getRotationMode().surfaceRotation);
        if (getRotationMode().isTransposed) {
            paddingBottom = paddingRight;
            paddingRight = paddingBottom;
        }

        if (mFixedCellWidth < 0 || mFixedCellHeight < 0) {
            int fixedPaddingRight = paddingRight / getCountX();
            int calculateCellHeight = DeviceProfile.calculateCellHeight(paddingBottom, getCountY());
            if (!(fixedPaddingRight == mCellWidth && calculateCellHeight == mCellHeight)) {
                mCellWidth = fixedPaddingRight;
                mCellHeight = calculateCellHeight;
                getShortcutsAndWidgets().setCellDimensions(mCellWidth, mCellHeight, getCountX(), getCountY());
            }
        }

        if (mFixedWidth > 0) {
            if (mFixedHeight > 0) {
                paddingRight = mFixedWidth;
                paddingBottom = mFixedHeight;
                getShortcutsAndWidgets().measure(MeasureSpec.makeMeasureSpec(paddingRight, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(paddingBottom, MeasureSpec.EXACTLY));
                int measuredWidth = getShortcutsAndWidgets().getMeasuredWidth();
                int measuredHeight = getShortcutsAndWidgets().getMeasuredHeight();
                if (mFixedWidth > 0 || mFixedHeight <= 0) {
                    setMeasuredDimension(widthSize, heightSize);
                } else {
                    setMeasuredDimension(measuredWidth, measuredHeight);
                }
                mWidth = -1;
            }
        }

        if (width == 0 || height == 0) {
            throw new RuntimeException("CellLayout cannot have UNSPECIFIED dimensions");
        }

        getShortcutsAndWidgets().measure(MeasureSpec.makeMeasureSpec(paddingRight, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(paddingBottom, MeasureSpec.EXACTLY));
        setMeasuredDimension(widthSize, heightSize);
        mWidth = -1;
    }

    @Override
    public void setInsets(Rect rect) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
        DeviceProfile dp = mActivity.getWallpaperDeviceProfile();
        Rect insets = dp.getInsets();
        if (dp.isVerticalBarLayout()) {
            lp.height = -1;
            if (dp.isSeascape()) {
                lp.gravity = 3;
                lp.width = dp.hotseatBarSizePx + insets.left;
            } else {
                lp.gravity = 5;
                lp.width = dp.hotseatBarSizePx + insets.right;
            }
        } else {
            lp.gravity = 80;
            lp.width = -1;
            lp.height = dp.hotseatBarSizePx + insets.bottom;
        }
        Rect padding = dp.getHotseatLayoutPadding();
        horizontal = !dp.isVerticalBarLayout() && !mActivity.getRotationMode().isTransposed
                && com.android.launcher3.Utilities.isQSBEnabled(getContext());
        int shift = horizontal ? Math.max(0, padding.bottom - insets.bottom - px(6)) : 0;
        setPadding(padding.left, padding.top + shift, padding.right, padding.bottom - shift);
        setLayoutParams(lp);
        InsettableFrameLayout.dispatchInsets(this, insets);
        mIsTransposed = mActivity.getRotationMode().isTransposed;
        setWillNotDraw(!mIsTransposed && !horizontal);
        AllAppsQsbContainer allAppsQsb = null;
        if (mIsTransposed) {
            BaseDragLayer dragLayer = mActivity.getDragLayer();
            if (dragLayer != null) {
                allAppsQsb = dragLayer.findViewById(R.id.search_container_all_apps);
            }
            mAllAppsQsb = allAppsQsb;
            return;
        }
        mAllAppsQsb = null;
    }
}
