package dev.freeframes;

import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.server.packs.resources.ResourceManager;

public record TranslationPlan(ResourceManager source, Map<String, LanguageInfo> languages, List<String> stack,
                              boolean rightToLeft, ClientLanguage language) {
    public boolean matches(ResourceManager current, List<String> codes, boolean bidi) {
        return source == current && stack.equals(codes) && rightToLeft == bidi;
    }
}
