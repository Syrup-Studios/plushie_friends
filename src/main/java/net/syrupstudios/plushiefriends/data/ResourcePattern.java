package net.syrupstudios.plushiefriends.data;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Wildcard-capable matcher for resource locations where '*' matches zero or more characters. */
public final class ResourcePattern {
    private final String namespacePattern;
    private final String pathPattern;
    private final boolean hasWildcard;
    private final String raw;

    private ResourcePattern(String namespacePattern, String pathPattern, String raw) {
        this.namespacePattern = namespacePattern;
        this.pathPattern = pathPattern;
        this.hasWildcard = namespacePattern.indexOf('*') >= 0 || pathPattern.indexOf('*') >= 0;
        this.raw = raw;
    }

    @Nullable
    public static ResourcePattern parseLootTable(String input) {
        return parse(input, ResourceLocation.DEFAULT_NAMESPACE);
    }

    @Nullable
    private static ResourcePattern parse(String input, String defaultNamespace) {
        if (input == null) {
            return null;
        }
        String trimmed = input.trim();
        if (trimmed.isEmpty()) {
            return null;
        }

        int colon = trimmed.indexOf(':');
        String namespace;
        String path;
        if (colon < 0) {
            namespace = defaultNamespace;
            path = trimmed;
        } else {
            if (trimmed.indexOf(':', colon + 1) >= 0) {
                return null;
            }
            namespace = trimmed.substring(0, colon);
            path = trimmed.substring(colon + 1);
        }

        if (!isValidNamespacePattern(namespace) || !isValidPathPattern(path)) {
            return null;
        }
        return new ResourcePattern(namespace, path, trimmed);
    }

    public String raw() {
        return raw;
    }

    public boolean matches(ResourceLocation id) {
        if (id == null) {
            return false;
        }
        if (!hasWildcard) {
            return namespacePattern.equals(id.getNamespace()) && pathPattern.equals(id.getPath());
        }
        return globMatch(namespacePattern, id.getNamespace()) && globMatch(pathPattern, id.getPath());
    }

    private static boolean isValidNamespacePattern(String value) {
        if (value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(c == '*' || c == '_' || c == '-' || c == '.' || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9'))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidPathPattern(String value) {
        if (value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(c == '*' || c == '_' || c == '-' || c == '.' || c == '/' || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9'))) {
                return false;
            }
        }
        return true;
    }

    private static boolean globMatch(String pattern, String text) {
        int pi = 0;
        int ti = 0;
        int starIdx = -1;
        int matchIdx = 0;

        while (ti < text.length()) {
            if (pi < pattern.length() && pattern.charAt(pi) == text.charAt(ti)) {
                pi++;
                ti++;
            } else if (pi < pattern.length() && pattern.charAt(pi) == '*') {
                starIdx = pi;
                matchIdx = ti;
                pi++;
            } else if (starIdx >= 0) {
                pi = starIdx + 1;
                matchIdx++;
                ti = matchIdx;
            } else {
                return false;
            }
        }

        while (pi < pattern.length() && pattern.charAt(pi) == '*') {
            pi++;
        }
        return pi == pattern.length();
    }
}
