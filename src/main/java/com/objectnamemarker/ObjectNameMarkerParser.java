package com.objectnamemarker;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class ObjectNameMarkerParser
{
    private static final Pattern PRESET_SUFFIX = Pattern.compile("[+-]?\\d+");
    private static final String HEX_COLOUR = "#([0-9a-fA-F]{6}(?:[0-9a-fA-F]{2})?)";
    private static final String COLOUR_PAIR = HEX_COLOUR + "(?:\\s*/\\s*" + HEX_COLOUR + ")?";
    private static final Pattern COLOUR_SUFFIX = Pattern.compile(COLOUR_PAIR);
    private static final Pattern INLINE_COLOURS = Pattern.compile(":\\s*" + COLOUR_PAIR + "(?=\\s*(?:,|#|$))");

    static Map<String, ObjectNameMarkerRule> parseMarkers(String input)
    {
        Map<String, ObjectNameMarkerRule> markers = new LinkedHashMap<>();

        for (String token : tokens(input))
        {
            String identifier = token;
            ObjectNameMarkerRule rule = ObjectNameMarkerRule.preset(1);
            int separator = token.lastIndexOf(":");

            if (separator >= 0)
            {
                String suffix = token.substring(separator + 1).trim();
                Matcher colours = COLOUR_SUFFIX.matcher(suffix);
                if (colours.matches())
                {
                    identifier = token.substring(0, separator);
                    Color fill = parseColour(colours.group(1));
                    Color border = colours.group(2) == null ? fill : parseColour(colours.group(2));
                    rule = ObjectNameMarkerRule.colours(fill, border);
                }
                else if (PRESET_SUFFIX.matcher(suffix).matches())
                {
                    identifier = token.substring(0, separator);
                    try
                    {
                        rule = ObjectNameMarkerRule.preset(Math.max(1, Integer.parseInt(suffix)));
                    }
                    catch (NumberFormatException ignored)
                    {
                        // Invalid preset numbers use preset 1.
                    }
                }
            }

            String normalizedName = normalizeSelector(identifier);

            if (!normalizedName.isEmpty())
            {
                // The last entry wins for a repeated name and area.
                markers.put(normalizedName, rule);
            }
        }

        return markers;
    }

    static ObjectNameMarkerRule findRule(Map<String, ObjectNameMarkerRule> markers, Set<String> identifiers)
    {
        for (String identifier : identifiers)
        {
            ObjectNameMarkerRule rule = markers.get(identifier);
            if (rule != null)
            {
                return rule;
            }
        }
        return null;
    }

    static String removeMarker(String input, String identifier)
    {
        String current = input == null ? "" : input;
        String normalizedIdentifier = normalizeSelector(identifier);
        boolean exists = parseMarkers(current).containsKey(normalizedIdentifier);

        if (!exists)
        {
            return current;
        }

        return replaceMarker(current, normalizedIdentifier, null);
    }

    static String setMarkerPreset(String input, String identifier, int preset)
    {
        String current = input == null ? "" : input;
        String normalizedIdentifier = normalizeSelector(identifier);
        if (normalizedIdentifier.isEmpty())
        {
            return current;
        }
        ObjectNameMarkerRule existingRule = parseMarkers(current).get(normalizedIdentifier);
        if (ObjectNameMarkerRule.preset(preset).equals(existingRule))
        {
            return current;
        }

        String replacement = identifier + ":" + preset;
        return replaceMarker(current, normalizedIdentifier, replacement);
    }

    private static String replaceMarker(String current, String normalizedIdentifier, String replacement)
    {
        List<String> lines = new ArrayList<>();
        boolean replaced = false;
        for (String line : current.split("\\R", -1))
        {
            int commentIndex = commentStart(line);
            String body = commentIndex >= 0 ? line.substring(0, commentIndex) : line;
            String comment = commentIndex >= 0 ? line.substring(commentIndex) : "";
            List<String> remaining = new ArrayList<>();
            boolean changed = false;

            for (String token : body.split(",", -1))
            {
                if (parseMarkers(token).containsKey(normalizedIdentifier))
                {
                    changed = true;
                    if (replacement != null && !replaced)
                    {
                        remaining.add(replacement);
                        replaced = true;
                    }
                }
                else if (!token.trim().isEmpty())
                {
                    remaining.add(token.trim());
                }
            }

            if (changed)
            {
                body = String.join(", ", remaining);
                lines.add(body + (body.isEmpty() || comment.isEmpty() ? "" : " ") + comment);
            }
            else
            {
                lines.add(line);
            }
        }
        String updated = String.join("\n", lines);
        if (replacement != null && !replaced)
        {
            // A new line keeps the new entry outside any trailing # comment.
            return updated.isEmpty() ? replacement : updated + "\n" + replacement;
        }
        return updated;
    }

    static String normalizeName(String name)
    {
        if (name == null)
        {
            return "";
        }

        return name.trim().toLowerCase(Locale.ROOT);
    }

    static boolean isObjectName(String name)
    {
        String normalized = normalizeName(name);
        return !normalized.isEmpty() && !"null".equals(normalized)
                && !PRESET_SUFFIX.matcher(normalized).matches();
    }

    private static String normalizeSelector(String selector)
    {
        if (selector == null)
        {
            return "";
        }
        String name = selector;
        String area = null;
        int separator = selector.lastIndexOf('@');
        if (separator >= 0)
        {
            name = selector.substring(0, separator);
            area = ObjectNameMarkerAreas.canonicalName(selector.substring(separator + 1));
            if (area == null)
            {
                return "";
            }
        }
        if (!isObjectName(name))
        {
            return "";
        }
        return normalizeName(name) + (area == null ? "" : "@" + normalizeName(area));
    }

    private static Color parseColour(String hex)
    {
        long value = Long.parseLong(hex, 16);
        if (hex.length() == 6)
        {
            return new Color((int) value);
        }
        // Eight digits use RRGGBBAA, with opacity in the final byte.
        return new Color((int) ((value >>> 8) | ((value & 0xff) << 24)), true);
    }

    private static int commentStart(String line)
    {
        Matcher colours = INLINE_COLOURS.matcher(line);
        int offset = 0;
        while (colours.find())
        {
            int hash = line.indexOf('#', offset);
            if (hash >= 0 && hash < colours.start())
            {
                return hash;
            }
            // Skip colour literals, but still recognise a following # comment.
            offset = colours.end();
        }
        return line.indexOf('#', offset);
    }

    private static List<String> tokens(String input)
    {
        List<String> tokens = new ArrayList<>();

        if (input == null || input.trim().isEmpty())
        {
            return tokens;
        }

        for (String rawLine : input.split("\\R"))
        {
            String line = rawLine.trim();

            int commentIndex = commentStart(line);
            if (commentIndex >= 0)
            {
                line = line.substring(0, commentIndex).trim();
            }

            if (line.isEmpty())
            {
                continue;
            }

            for (String token : line.split(","))
            {
                String trimmed = token.trim();

                if (!trimmed.isEmpty())
                {
                    tokens.add(trimmed);
                }
            }
        }

        return tokens;
    }
}
