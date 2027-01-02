package com.android.launcher3.customization;

import android.content.Context;
import android.view.View;

import com.android.launcher3.BaseDraggingActivity;
import com.android.launcher3.ItemInfo;
import com.android.launcher3.Launcher;
import com.android.launcher3.R;
import com.android.launcher3.popup.SystemShortcut;
import com.android.launcher3.popup.SystemShortcutFactory;

@SuppressWarnings("unused")
public class ShadeShortcutFactory extends SystemShortcutFactory {
    public ShadeShortcutFactory(Context context) {
        super(new BottomSheetShortcut(),
                new SystemShortcut.Widgets(),
                new StealthShortcut(),
                new SystemShortcut.Install(),
                new SystemShortcut.Uninstall(),
                new SystemShortcut.DismissPrediction());
    }

    private static boolean isStealthEnrolled(Context ctx, ItemInfo itemInfo) {
        if (itemInfo == null || itemInfo.getTargetComponent() == null) return false;
        String pkg = itemInfo.getTargetComponent().getPackageName();
        if (pkg == null || "com.android.stealthprofiles".equals(pkg)
                || ctx.getPackageName().equals(pkg)) {
            return false;
        }
        java.io.File f = new java.io.File(ctx.getFilesDir(), ".stealth_enrolled");
        if (!f.isFile() || !f.canRead()) return false;
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (pkg.equals(line.trim())) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static class StealthShortcut extends SystemShortcut<Launcher> {
        public StealthShortcut() {
            super(R.drawable.ic_stealth_shortcut, R.string.app_info_drop_target_label);
        }

        @Override
        public void setIconAndLabelFor(View iconView, android.widget.TextView labelView) {
            iconView.setBackgroundResource(R.drawable.ic_stealth_shortcut);
            labelView.setText("Stealth");
        }

        @Override
        public void setIconAndContentDescriptionFor(android.widget.ImageView view) {
            view.setImageResource(R.drawable.ic_stealth_shortcut);
            view.setContentDescription("Stealth");
        }

        @Override
        public View.OnClickListener getOnClickListener(Launcher launcher, ItemInfo itemInfo) {
            if (!isStealthEnrolled(launcher, itemInfo)) return null;
            final String pkg = itemInfo.getTargetComponent().getPackageName();
            return (view) -> {
                dismissTaskMenuView(launcher);
                android.content.Intent i = new android.content.Intent();
                i.setClassName("com.android.stealthprofiles",
                        "com.android.stealthprofiles.ProfileQuickSwitchActivity");
                i.putExtra("pkg", pkg);
                i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                        | android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION);
                try {
                    launcher.startActivity(i);
                } catch (Throwable ignored) {}
            };
        }
    }


    public static class BottomSheetShortcut extends SystemShortcut.AppInfo {
        @Override
        public View.OnClickListener getOnClickListener(
                BaseDraggingActivity activity, ItemInfo itemInfo) {
            Launcher launcher = (Launcher) activity;
            final View.OnClickListener aiListener = super.getOnClickListener(launcher, itemInfo);
            return new View.OnClickListener() {
                private InfoBottomSheet cbs;

                @Override
                public void onClick(View v) {
                    if (cbs == null) {
                        dismissTaskMenuView(launcher);
                        cbs = (InfoBottomSheet) launcher.getLayoutInflater().inflate(
                                R.layout.app_info_bottom_sheet,
                                launcher.getDragLayer(),
                                false);
                        cbs.setOnAppInfoClick(aiListener);
                        cbs.populateAndShow(itemInfo);
                    }
                }
            };
        }
    }
}
