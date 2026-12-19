package com.objectnamemarker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

class ObjectNameMarkerParser
{
    private static final Pattern PRESET_SUFFIX = Pattern.compile("[+-]?\\d+");

    static Map<String, Integer> parseMarkers(String input)
    {
        Map<String, Integer> markers = new LinkedHashMap<>();

        for (String token : tokens(input))
        {
            String identifier = token;
            int preset = 1; // Entries without a suffix use preset 1.
            int separator = token.lastIndexOf(":");

            if (separator >= 0
                    && PRESET_SUFFIX.matcher(token.substring(separator + 1).trim()).matches())
            {
                identifier = token.substring(0, separator);
                try
                {
                    preset = Math.max(1, Integer.parseInt(token.substring(separator + 1).trim()));
                }
                catch (NumberFormatException ignored)
                {
                    preset = 1;
                }
            }

            String normalizedName = normalizeName(identifier);

            if (!normalizedName.isEmpty())
            {
                // The last entry wins when the same name or ID is configured more than once.
                markers.put(normalizedName, preset);
            }
        }

        return markers;
    }

    static Integer findPreset(Map<String, Integer> markers, Set<String> identifiers)
    {
        for (String identifier : identifiers)
        {
            Integer preset = markers.get(identifier);
            if (preset != null)
            {
                return preset;
            }
        }
        return null;
    }

    static String removeMarker(String input, String identifier)
    {
        String current = input == null ? "" : input;
        String normalizedIdentifier = normalizeName(identifier);
        boolean exists = parseMarkers(current).containsKey(normalizedIdentifier);

        if (!exists)
        {
            return current;
        }

        return replaceMarker(current, normalizedIdentifier, null);
    }

    static String setMarkerPreset(String input, String identifier, int preset)
    {
        return setMarkerPreset(input, identifier, preset, null);
    }

    static String setMarkerPreset(String input, String identifier, int preset, String objectName)
    {
        String current = input == null ? "" : input;
        String normalizedIdentifier = normalizeName(identifier);
        Integer existingPreset = parseMarkers(current).get(normalizedIdentifier);
        if (existingPreset != null && existingPreset == preset)
        {
            return current;
        }

        String replacement = identifier + ":" + preset;
        if (existingPreset == null && objectName != null && !objectName.trim().isEmpty())
        {
            replacement += " #" + objectName.replaceAll("\\R", " ").trim();
        }
        return replaceMarker(current, normalizedIdentifier, replacement);
    }

    private static String replaceMarker(String current, String normalizedIdentifier, String replacement)
    {
        List<String> lines = new ArrayList<>();
        boolean replaced = false;
        for (String line : current.split("\\R", -1))
        {
            int commentIndex = line.indexOf("#");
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

        return name.trim().toLowerCase();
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

            int commentIndex = line.indexOf("#");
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
