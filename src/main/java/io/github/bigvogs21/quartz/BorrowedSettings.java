package io.github.bigvogs21.quartz;

import baritone.api.Settings;

import java.util.ArrayList;
import java.util.List;

/** Changes Baritone's global settings for a session and puts the player's own values back afterwards. */
final class BorrowedSettings {
    private final List<Runnable> restores = new ArrayList<>();

    <T> void set(Settings.Setting<T> setting, T value) {
        T original = setting.value;
        restores.add(() -> setting.value = original);
        setting.value = value;
    }

    void restore() {
        for (int i = restores.size() - 1; i >= 0; i--) {
            restores.get(i).run();
        }
        restores.clear();
    }
}
