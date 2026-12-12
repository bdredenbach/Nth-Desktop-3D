package com.nth.desktop3d;

import android.app.Instrumentation;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Move the original folder with a touch gesture, then open it from its new space. */
public final class DockFolderMoveSmoke extends Trial093Support {
    private final LauncherStore.Item folder = new LauncherStore.Item("folder", "Dock fixture");
    private final LauncherStore.Item child = new LauncherStore.Item("builtin:calculator", "Calculator");

    public DockFolderMoveSmoke(Instrumentation test, MainActivity activity, String output) {
        super(test, activity, output);
    }

    public void run() throws Exception {
        snapshot();
        try {
            main(() -> {
                call(activity, "closePanel");
                store.page = store.mode = 0;
                store.reducedMotion = true;
                store.ambient = false;
                try {
                    LayeredScene.write(activity, new LayeredScene.Document(), false);
                } catch (Exception error) {
                    throw new AssertionError(error);
                }
                folder.cellX = folder.cellY = 1;
                folder.folderSort = 1;
                folder.children.add(child);
                store.pages.get(0).clear();
                store.pages.get(0).add(folder);
                store.dock.item(0, new LauncherStore.Item("builtin:settings", "Settings"));
                store.dock.leaveEmpty(1);
                store.preferences.edit().putBoolean("lock_layout", false).putBoolean("dock_content", true)
                        .putInt("wallpaper_source", 3).putInt("dock_space_count", 2).putBoolean("folder_pattern_page_0", false)
                        .putBoolean(AutoGrid.key("enabled", 0), false).apply();
                store.save();
                call(activity, "applySettings", true);
            });
            // Cold Home can finish layout before Android publishes its input window.
            long deadline = SystemClock.uptimeMillis() + 75_000;
            java.util.concurrent.atomic.AtomicBoolean ready = new java.util.concurrent.atomic.AtomicBoolean();
            do {
                main(() -> ready.set(activity.hasWindowFocus() && !(Boolean) field(activity, "loading")));
                if (!ready.get()) SystemClock.sleep(100);
            } while (!ready.get() && SystemClock.uptimeMillis() < deadline);
            check(ready.get(), "Cold Home did not receive input focus");
            test.waitForIdleSync();
            dragTo(0);
            main(() -> {
                check(store.pages.get(0).contains(folder), "Occupied dock space took the folder");
                check(store.dock.slots.get(0).item.key.equals("builtin:settings"), "Dock shortcut was replaced");
            });
            dragTo(1);
            main(() -> {
                check(!store.pages.get(0).contains(folder) && store.dock.slots.get(1).item == folder,
                        "The gesture did not move the original folder");
                LauncherStore reload = new LauncherStore(activity);
                LauncherStore.Item saved = reload.dock.slots.get(1).item;
                check(saved.id.equals(folder.id) && saved.folderSort == 1 && saved.children.size() == 1 &&
                        saved.children.get(0).id.equals(child.id), "Saved folder lost its identity, order or shortcut");
                check(reload.pages.get(0).isEmpty(), "Desktop copy survived reload");
                View tile = activity.folderDock().findViewWithTag("shortcut:" + folder.id);
                check(tile != null && tile.performClick(), "Dock folder cannot be opened");
                check(field(activity, "openFolder") == folder, "Dock opened a different folder");
            });
        } finally {
            main(() -> ((DrawerDragController) field(activity, "drawerDrags")).cancel());
            restore();
        }
    }

    private void dragTo(int slot) {
        DrawerDragController drag = (DrawerDragController) field(activity, "drawerDrags");
        await(() -> desktop.findViewWithTag("shortcut:" + folder.id) != null &&
                desktop.findViewWithTag("shortcut:" + folder.id).isLaidOut(), "Desktop folder failed to lay out");
        View tile = desktop.findViewWithTag("shortcut:" + folder.id);
        await(() -> tile.isShown() && tile.hasWindowFocus() && !tile.isLayoutRequested()
                && !desktop.isLayoutRequested(), "Folder did not regain input after dock update");
        Rect source = rect(tile);
        Rect destination = rect(activity.folderDock().getChildAt(slot));
        int x = source.centerX(), y = source.centerY();
        long down = SystemClock.uptimeMillis();
        pointer(down, MotionEvent.ACTION_DOWN, x, y);
        await(tile::isPressed, "Pointer down did not reach the folder before drag to space " + slot);
        SystemClock.sleep(ViewConfiguration.getLongPressTimeout());
        main(() -> {}); // Deliver the tile's scheduled hold before moving the finger.
        pointer(down, MotionEvent.ACTION_MOVE, x + Ui.dp(activity, 18), y);
        await(drag::tracking, "Long-press and move did not start the folder drag");
        move(down, x + Ui.dp(activity, 18), y, destination.centerX(), destination.centerY());
        pointer(down, MotionEvent.ACTION_UP, destination.centerX(), destination.centerY());
        await(() -> !drag.active(), "Dock drop did not finish");
    }
}
