package com.objectnamemarker;

import java.awt.Color;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static com.objectnamemarker.ObjectNameMarkerRule.preset;
import static com.objectnamemarker.ObjectNameMarkerRule.colours;

public class ObjectNameMarkerParserTest
{
    @Test
    public void acceptsNamesCommentsAndLineBreaksButIgnoresNumericIds()
    {
        assertEquals(Map.of("bank booth", preset(1), "tree", preset(1)),
                ObjectNameMarkerParser.parseMarkers(" BANK BOOTH, 123\nTree # comment\n456,, "));
    }

    @Test
    public void numericIdsAreIgnoredWithAllSupportedSuffixesAndAreas()
    {
        for (String name : Arrays.asList("1234", "+1234", "-1234", "999999999999999999999"))
        {
            for (String area : Arrays.asList("", "@Lumbridge"))
            {
                for (String suffix : Arrays.asList("", ":2", ":#ff00ff", ":#ff00ff80/#00ff00"))
                {
                    assertEquals(name + area + suffix, Collections.emptyMap(),
                            ObjectNameMarkerParser.parseMarkers(name + area + suffix));
                }
            }
        }
    }

    @Test
    public void parsesPresetSuffixesForGlobalAndAreaSpecificNames()
    {
        assertEquals(Map.of("bank booth", preset(3), "tree@lumbridge", preset(2), "door", preset(1)),
                ObjectNameMarkerParser.parseMarkers("Bank booth:3, Tree @ LUMBRIDGE : 2\nDoor # comment"));
    }

    @Test
    public void invalidNumericPresetSuffixesFallBackToOne()
    {
        assertEquals(Map.of("bank booth", preset(1), "tree", preset(1), "door@lumbridge", preset(1)),
                ObjectNameMarkerParser.parseMarkers("Bank booth:0, Tree:-1, Door@Lumbridge:999999999999999999999"));
    }

    @Test
    public void preservesColonsThatArePartOfAnObjectName()
    {
        assertEquals(Map.of("bank booth:custom", preset(1), "bank:booth", preset(2)),
                ObjectNameMarkerParser.parseMarkers("Bank booth:custom, Bank:booth:2"));
    }

    @Test
    public void theLastDuplicateWinsWithoutReplacingRulesForOtherAreas()
    {
        assertEquals(Map.of("tree", preset(1), "tree@lumbridge", preset(3), "tree@fossil island", preset(2)),
                ObjectNameMarkerParser.parseMarkers(
                        "Tree:2, Tree@Lumbridge:1, Tree@Fossil Island:2, TREE@LUMBRIDGE:3, Tree"));
    }

    @Test
    public void emptyNamesNullNamesAndUnknownAreasDoNotCreateGlobalRules()
    {
        assertEquals(Collections.emptyMap(), ObjectNameMarkerParser.parseMarkers(null));
        assertEquals(Collections.emptyMap(), ObjectNameMarkerParser.parseMarkers(
                " , :2\n# comment\nnull, @Lumbridge:1, Tree@:2, Tree@not a known place:2"));
    }

    @Test
    public void areaRulesTakePriorityAndGlobalRulesRemainTheFallback()
    {
        Map<String, ObjectNameMarkerRule> rules = ObjectNameMarkerParser.parseMarkers(
                "Tree@Lumbridge:2, Tree@Fossil Island:3, Tree:1");
        assertEquals(preset(2), ObjectNameMarkerParser.findRule(rules,
                new LinkedHashSet<>(Arrays.asList("tree@lumbridge", "tree"))));
        assertEquals(preset(1), ObjectNameMarkerParser.findRule(rules, Collections.singleton("tree")));
        assertNull(ObjectNameMarkerParser.findRule(rules, Collections.singleton("door")));
    }

    @Test
    public void areaNamesAreCaseInsensitiveRegardlessOfTheUsersLocale()
    {
        Locale previous = Locale.getDefault();
        try
        {
            Locale.setDefault(new Locale("tr", "TR"));
            assertEquals(Map.of("mushroom@fossil island", preset(2)),
                    ObjectNameMarkerParser.parseMarkers("MUSHROOM@FOSSIL ISLAND:2"));
        }
        finally
        {
            Locale.setDefault(previous);
        }
    }

    @Test
    public void addingMarkersPreservesCommentsAndExistingPresetAssignments()
    {
        assertEquals("Bank booth:2 # comment\nTree@Lumbridge:1",
                ObjectNameMarkerParser.setMarkerPreset("Bank booth:2 # comment", "Tree@Lumbridge", 1));
        assertEquals(" TREE:3 # keep this preset",
                ObjectNameMarkerParser.setMarkerPreset(" TREE:3 # keep this preset", "Tree", 3));
    }

    @Test
    public void invalidSelectorsCannotBeAddedThroughTheMarkerEditor()
    {
        for (String selector : Arrays.asList(null, "", "null", "1234", "1234@Lumbridge", "Tree@Unknown area"))
        {
            assertEquals("Door:2 # keep",
                    ObjectNameMarkerParser.setMarkerPreset("Door:2 # keep", selector, 1));
        }
    }

    @Test
    public void removingAScopedMarkerPreservesGlobalRulesOtherAreasAndComments()
    {
        assertEquals("Tree:1, Tree@Fossil Island:3 # keep\nTree stump:3\n# notes",
                ObjectNameMarkerParser.removeMarker(
                        "Tree:1, Tree@Lumbridge:2, Tree@Fossil Island:3 # keep\nTree stump:3\nTREE@LUMBRIDGE:1 # notes",
                        "Tree@Lumbridge"));
    }

    @Test
    public void removingAGlobalMarkerDoesNotRemoveAreaSpecificRules()
    {
        assertEquals("Tree@Lumbridge:2 # keep",
                ObjectNameMarkerParser.removeMarker("Tree:1, Tree@Lumbridge:2 # keep", "Tree"));
    }

    @Test
    public void ignoredLegacyIdRulesRemainUntouchedWhenEditingNames()
    {
        assertEquals("1234:2 # old entry\nTree:1",
                ObjectNameMarkerParser.setMarkerPreset("1234:2 # old entry", "Tree", 1));
        assertEquals("1234:2 # old entry", ObjectNameMarkerParser.removeMarker("1234:2 # old entry", "1234"));
    }

    @Test
    public void assigningAPresetReplacesOnlyTheSameNameAndArea()
    {
        assertEquals("Tree@Lumbridge:2, Tree@Fossil Island:3 # keep\n# notes",
                ObjectNameMarkerParser.setMarkerPreset(
                        "Tree@Lumbridge:1, Tree@Fossil Island:3 # keep\nTREE@LUMBRIDGE:3 # notes",
                        "Tree@Lumbridge", 2));
    }

    @Test
    public void assigningPresetOneWritesItsSuffixAndTheSamePresetPreservesText()
    {
        assertEquals("Tree:1 # keep", ObjectNameMarkerParser.setMarkerPreset("Tree:3 # keep", "Tree", 1));
        assertEquals(" TREE@LUMBRIDGE:2 # keep",
                ObjectNameMarkerParser.setMarkerPreset(" TREE@LUMBRIDGE:2 # keep", "Tree@Lumbridge", 2));
        assertEquals("Tree:1", ObjectNameMarkerParser.setMarkerPreset(null, "Tree", 1));
    }

    @Test
    public void parsesOpaqueHexColoursAlongsidePresetsAndComments()
    {
        assertEquals(Map.of(
                "mushroom@fossil island", colours(Color.MAGENTA, Color.MAGENTA),
                "tree", colours(Color.RED, Color.BLUE), "door", preset(2)),
                ObjectNameMarkerParser.parseMarkers(
                        "Mushroom@Fossil Island:#ff00ff, Tree : #FF0000 / #0000FF, Door:2 # notes"));
    }

    @Test
    public void eightDigitColoursUseTrailingAlphaIncludingTransparentAndOpaque()
    {
        assertEquals(Map.of(
                "mushroom", colours(new Color(255, 0, 255, 128), new Color(255, 0, 255, 128)),
                "tree@lumbridge", colours(new Color(0, 255, 0, 0), new Color(0, 0, 255, 255)),
                "door", colours(new Color(0, 0, 0, 0), Color.WHITE)),
                ObjectNameMarkerParser.parseMarkers(
                        "Mushroom:#ff00ff80 # notes\nTree@Lumbridge:#00ff0000/#0000ffff, Door:#00000000/#ffffff"));
    }

    @Test
    public void commentsCanContainHexAndAreaTextWithoutCreatingMarkers()
    {
        assertEquals(Map.of("tree", colours(Color.RED, Color.RED)),
                ObjectNameMarkerParser.parseMarkers(
                        "# Door@Lumbridge:#0000ff\nTree:#ff0000 # #00ff00, Door@Fossil Island:2\n#Mushroom:#ff00ff"));
        assertEquals(Map.of("tree", preset(1)),
                ObjectNameMarkerParser.parseMarkers("Tree #abcdef, Door:#ff00ff"));
    }

    @Test
    public void malformedHexColoursDoNotMatchTheIntendedObject()
    {
        for (String hex : Arrays.asList("#fff", "#12345", "#1234567", "#123456789", "#gg0000", "#ff0000/#bad"))
        {
            assertNull(hex, ObjectNameMarkerParser.parseMarkers("Tree:" + hex).get("tree"));
            assertNull(hex, ObjectNameMarkerParser.parseMarkers("Tree@Lumbridge:" + hex).get("tree@lumbridge"));
        }
    }

    @Test
    public void duplicateRulesWorkAcrossHexColoursAndPresets()
    {
        assertEquals(Map.of("tree", preset(2)),
                ObjectNameMarkerParser.parseMarkers("Tree:#ff00ff, Tree:2"));
        assertEquals(Map.of("tree@lumbridge", colours(Color.BLUE, Color.BLUE)),
                ObjectNameMarkerParser.parseMarkers("Tree@Lumbridge:2, Tree@Lumbridge:#0000ff"));
    }

    @Test
    public void removingHexRulesPreservesOtherColoursAndRealComments()
    {
        assertEquals("Door:#00ff0033/#0000ff, Bank booth:2 #Tree",
                ObjectNameMarkerParser.removeMarker(
                        "Tree@Lumbridge:#ff00ff80, Door:#00ff0033/#0000ff, Bank booth:2 #Tree", "Tree@Lumbridge"));
        assertEquals("#Tree",
                ObjectNameMarkerParser.removeMarker("Tree:#ff00ff80/#00ff00 #Tree", "Tree"));
    }

    @Test
    public void assigningAPresetReplacesHexWithoutLosingCommentsOrOtherRules()
    {
        assertEquals("Tree@Lumbridge:1, Door:#00ff0050 # notes",
                ObjectNameMarkerParser.setMarkerPreset(
                        "Tree@Lumbridge:#ff00ff80/#00ff00, Door:#00ff0050 # notes", "Tree@Lumbridge", 1));
        assertEquals("Door:#00ff0050 # notes\nTree:3",
                ObjectNameMarkerParser.setMarkerPreset("Door:#00ff0050 # notes", "Tree", 3));
    }

    @Test
    public void colourSuffixesCanBeFollowedImmediatelyByComments()
    {
        assertEquals(Map.of("tree@lumbridge", colours(Color.MAGENTA, Color.MAGENTA)),
                ObjectNameMarkerParser.parseMarkers("Tree@Lumbridge:#ff00ff# notes, Door:2"));
    }
}
