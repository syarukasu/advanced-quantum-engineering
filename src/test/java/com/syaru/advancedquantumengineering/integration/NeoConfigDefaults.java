package com.syaru.advancedquantumengineering.integration;

import com.electronwill.nightconfig.core.CommentedConfig;
import java.nio.file.Path;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class NeoConfigDefaults {
    private NeoConfigDefaults() {
    }

    public static void load(ModConfigSpec spec, CommentedConfig defaults) throws ReflectiveOperationException {
        spec.correct(defaults);
        Class<?> loaded = Class.forName("net.neoforged.fml.config.LoadedConfig");
        var constructor = loaded.getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        constructor.setAccessible(true);
        spec.acceptConfig((IConfigSpec.ILoadedConfig) constructor.newInstance(defaults, null, null));
    }
}
