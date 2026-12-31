package dev.freeframes;

import static dev.freeframes.FeatureText.text;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.option.OptionFlag;
import net.caffeinemc.mods.sodium.api.config.structure.BooleanOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.PageBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class SodiumMenu implements ConfigEntryPoint {
    private static final Identifier ICON = Identifier.fromNamespaceAndPath("freeframes", "menu.png");
    private static final int COLOR = 0xFFFFB454;

    private final Map<Feature, Boolean> changes = new EnumMap<>(Feature.class);

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        try {
            var pages = pages(builder);
            var section = builder.registerOwnModOptions().setIcon(ICON).setColorTheme(builder.createColorTheme().setBaseThemeRGB(COLOR));
            pages.forEach(section::addPage);
        } catch (RuntimeException | LinkageError failure) {
            Log.LOG.warn("Cannot add settings to the video settings of Sodium. Use /freeframes instead.", failure);
        }
    }

    private List<PageBuilder> pages(ConfigBuilder builder) {
        var pages = new ArrayList<PageBuilder>();
        for (var page : SettingsPage.values()) {
            var group = builder.createOptionGroup();
            for (var feature : page.features) group.addOption(option(builder, feature));
            pages.add(builder.createOptionPage().setName(text(page.key)).addOptionGroup(group));
        }
        pages.add(builder.createExternalPage().setName(text("presets")).setScreenConsumer(parent -> Minecraft.getInstance().gui.setScreen(new OptionsScreen(parent))));
        return pages;
    }

    private BooleanOptionBuilder option(ConfigBuilder builder, Feature feature) {
        var option = builder.createBooleanOption(Identifier.fromNamespaceAndPath("freeframes", feature.name().toLowerCase(Locale.ROOT)))
            .setName(FeatureText.name(feature))
            .setTooltip(on -> FeatureText.hint(feature))
            .setEnabled(!FeatureText.unavailable(feature))
            .setDefaultValue(true)
            .setBinding(on -> changes.put(feature, on), () -> changes.getOrDefault(feature, Settings.copy().contains(feature)))
            .setStorageHandler(this::save);
        return feature.restart ? option.setFlags(OptionFlag.REQUIRES_GAME_RESTART) : option;
    }

    private void save() {
        var choices = Settings.copy();
        changes.forEach((feature, on) -> {
            if (on) choices.add(feature);
            else choices.remove(feature);
        });
        changes.clear();
        try {
            if (!choices.equals(Settings.copy())) Settings.save(choices);
        } catch (IOException failure) {
            Log.LOG.warn("Could not save settings", failure);
        }
    }
}
