package dev.loadweave;

import static dev.loadweave.FeatureText.text;

import java.io.IOException;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class OptionsScreen extends Screen {
    private record Page(String key, List<Feature> features) {}

    private static final List<Page> PAGES = List.of(
        new Page("play", List.of(Feature.MESHES, Feature.PACING, Feature.SIDEBAR, Feature.AMBIENT, Feature.RELOAD_FIX, Feature.SKY_FIX)),
        new Page("loading", List.of(Feature.LOADING_PAGES, Feature.SMOOTH, Feature.TRANSITIONS, Feature.BACKGROUND, Feature.FAST_LANGUAGE)),
        new Page("resources", List.of(Feature.ZIP, Feature.FONTS, Feature.TRANSLATIONS, Feature.ATLAS, Feature.SHAPES, Feature.REPORT))
    );

    private static final int MAX_WIDTH = 304;
    private static final int MARGIN = 8;
    private static final int GAP = 4;
    private static final int ROW_GAP = 2;
    private static final int HEADER_HEIGHT = 44;
    private static final int FOOTER_HEIGHT = 44;

    private final Screen parent;
    private final EnumSet<Feature> choices = Settings.copy();
    private final Map<Feature, Button> toggles = new EnumMap<>(Feature.class);
    private HeaderAndFooterLayout layout;
    private Button preset;
    private int page;
    private boolean failed;

    public OptionsScreen(Screen parent) {
        super(Component.translatable("loadweave.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);
        int width = Math.min(MAX_WIDTH, this.width - 2 * MARGIN);
        int third = (width - 2 * GAP) / 3;

        var header = layout.addToHeader(LinearLayout.vertical().spacing(GAP));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(title, font));
        var tabs = header.addChild(LinearLayout.horizontal().spacing(GAP));
        for (int i = 0; i < PAGES.size(); i++) {
            int target = i;
            var tab = tabs.addChild(Button.builder(text(PAGES.get(i).key), button -> {
                page = target;
                rebuildWidgets();
            }).width(third).build());
            tab.active = i != page;
        }

        var rows = layout.addToContents(LinearLayout.vertical().spacing(ROW_GAP), cell -> cell.alignVerticallyTop().paddingTop(GAP));
        toggles.clear();
        for (var feature : PAGES.get(page).features) rows.addChild(toggle(feature, width));

        var footer = layout.addToFooter(LinearLayout.vertical().spacing(GAP));
        footer.defaultCellSetting().alignHorizontallyCenter();
        footer.addChild(new StringWidget(failed ? text("writeError").withStyle(ChatFormatting.RED)
            : text("note").withStyle(ChatFormatting.GRAY), font));
        var actions = footer.addChild(LinearLayout.horizontal().spacing(GAP));
        preset = actions.addChild(Button.builder(CommonComponents.EMPTY, button -> {
            var next = Preset.after(Preset.of(choices)).features();
            choices.clear();
            choices.addAll(next);
            toggles.forEach((feature, toggle) -> toggle.setMessage(label(feature)));
            showPreset();
        }).width(third).build());
        showPreset();
        actions.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).width(third).build());
        actions.addChild(Button.builder(CommonComponents.GUI_DONE, button -> save()).width(third).build());

        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
    }

    private Button toggle(Feature feature, int width) {
        var notice = FeatureText.notice(feature);
        var tooltip = text(feature.key + ".hint");
        if (notice != null) tooltip.append("\n").append(notice);
        var toggle = Button.builder(label(feature), button -> {
            if (!choices.remove(feature)) choices.add(feature);
            button.setMessage(label(feature));
            showPreset();
        }).width(width).tooltip(Tooltip.create(tooltip)).build();
        toggle.active = !unavailable(feature);
        toggles.put(feature, toggle);
        return toggle;
    }

    private void showPreset() {
        var current = Preset.of(choices);
        String key = current == null ? "preset.custom" : current.key;
        preset.setMessage(text(key));
        preset.setTooltip(Tooltip.create(text("preset.hint").append("\n").append(text(key + ".hint"))));
    }

    private static boolean unavailable(Feature feature) {
        return Settings.SYSTEM.unavailable(feature) != null || feature.yields();
    }

    private Component label(Feature feature) {
        var name = FeatureText.name(feature);
        if (feature.restart) name.append(" *");
        if (unavailable(feature)) return name.append("  ").append(text("unavailable"));
        return name.append("  ").append(FeatureText.state(choices.contains(feature)));
    }

    private void save() {
        try {
            if (!choices.equals(Settings.copy())) Settings.save(choices);
            onClose();
        } catch (IOException failure) {
            Log.LOG.warn("Could not save settings", failure);
            failed = true;
            rebuildWidgets();
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
