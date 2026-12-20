package com.objectnamemarker;

import java.awt.Color;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static com.objectnamemarker.ObjectNameMarkerRule.preset;
import static com.objectnamemarker.ObjectNameMarkerRule.colours;

public class ObjectNameMarkerParserTest
{
    @Test
    public void acceptsNamesAndIdsTogetherWithCommentsAndLineBreaks()
    {
        assertEquals(
                Map.of("bank booth", preset(1), "123", preset(1), "456", preset(1)),
                ObjectNameMarkerParser.parseMarkers(" BANK BOOTH, 123\n456 # comment\n123,, ")
        );
    }

    @Test
    public void parsesPresetSuffixesForNamesAndIds()
    {
        assertEquals(
                Map.of("bank booth", preset(3), "123", preset(2), "456", preset(1)),
                ObjectNameMarkerParser.parseMarkers("Bank booth:3, 123 : 2\n456 # comment")
        );
    }

    @Test
    public void numericSuffixesNowSelectPresetsInsteadOfTileExpansion()
    {
        assertEquals(
                Map.of("bank booth", preset(2)),
                ObjectNameMarkerParser.parseMarkers("Bank booth:1, Bank booth:2")
        );
    }

    @Test
    public void invalidNumericPresetSuffixesFallBackToOne()
    {
        assertEquals(
                Map.of("bank booth", preset(1), "tree", preset(1), "123", preset(1)),
                ObjectNameMarkerParser.parseMarkers("Bank booth:0, Tree:-1, 123:999999999999999999999")
        );
    }

    @Test
    public void preservesColonsThatArePartOfAnObjectName()
    {
        assertEquals(
                Map.of("bank booth:custom", preset(1), "bank:booth", preset(2)),
                ObjectNameMarkerParser.parseMarkers("Bank booth:custom, Bank:booth:2")
        );
    }

    @Test
    public void theLastDuplicateRuleWinsEvenWhenEarlierTextRepeats()
    {
        assertEquals(Map.of("tree", preset(1)), ObjectNameMarkerParser.parseMarkers("Tree:1, Tree:2, Tree:1"));
        assertEquals(Map.of("tree", preset(1)), ObjectNameMarkerParser.parseMarkers("Tree:1, Tree"));
    }

    @Test
    public void ignoresEmptyNamesAndCommentOnlyInput()
    {
        assertEquals(Collections.emptyMap(), ObjectNameMarkerParser.parseMarkers(null));
        assertEquals(Collections.emptyMap(), ObjectNameMarkerParser.parseMarkers(" , :2\n# comment\n"));
    }

    @Test
    public void specificIdsTakePrecedenceOverSharedObjectNames()
    {
        assertEquals(
                preset(2),
                ObjectNameMarkerParser.findRule(
                        ObjectNameMarkerParser.parseMarkers("Tree:1, 123:2"),
                        new LinkedHashSet<>(Arrays.asList("123", "tree")))
        );
        assertNull(ObjectNameMarkerParser.findRule(Map.of("tree", preset(1)), Collections.singleton("door")));
    }

    @Test
    public void addingMarkersPreservesCommentsAndExistingPresetAssignments()
    {
        assertEquals("Bank booth:2 # comment\nTree:1",
                ObjectNameMarkerParser.setMarkerPreset("Bank booth:2 # comment", "Tree", 1));
        assertEquals("TREE:3 # keep this preset",
                ObjectNameMarkerParser.setMarkerPreset("TREE:3 # keep this preset", "Tree", 3));
        assertEquals("1234:1", ObjectNameMarkerParser.setMarkerPreset(null, "1234", 1));
    }

    @Test
    public void removingMarkersPreservesOtherEntriesAndComments()
    {
        assertEquals("Bank booth:2 # keep\nTree stump:3\n# notes",
                ObjectNameMarkerParser.removeMarker("Tree:1, Bank booth:2 # keep\nTree stump:3\nTree:2 # notes", "Tree"));
        assertEquals("", ObjectNameMarkerParser.removeMarker("1234:2", "1234"));
    }

    @Test
    public void assigningAPresetReplacesMatchesAndPreservesCommentsAndOtherRules()
    {
        assertEquals("Tree:2, Bank booth:3 # keep\n# notes",
                ObjectNameMarkerParser.setMarkerPreset("Tree:1, Bank booth:3 # keep\nTREE:3 # notes", "Tree", 2));
        assertEquals("Bank booth:2 # comment\n1234:3",
                ObjectNameMarkerParser.setMarkerPreset("Bank booth:2 # comment", "1234", 3));
    }

    @Test
    public void assigningPresetOneWritesItsSuffixAndSamePresetPreservesTheOriginalText()
    {
        assertEquals("Tree:1 # keep", ObjectNameMarkerParser.setMarkerPreset("Tree:3 # keep", "Tree", 1));
        assertEquals(" TREE:2 # keep", ObjectNameMarkerParser.setMarkerPreset(" TREE:2 # keep", "Tree", 2));
        assertEquals("1234:1", ObjectNameMarkerParser.setMarkerPreset(null, "1234", 1));
    }

    @Test
    public void newIdMarksIncludeTheObjectNameWithoutReplacingExistingComments()
    {
        assertEquals("1234:3 #Tree", ObjectNameMarkerParser.setMarkerPreset("", "1234", 3, "Tree"));
        assertEquals("Bank booth:1 # keep\n1234:2 #Tree",
                ObjectNameMarkerParser.setMarkerPreset("Bank booth:1 # keep", "1234", 2, "Tree"));
        assertEquals("1234:2, Door:1 # custom note",
                ObjectNameMarkerParser.setMarkerPreset("1234:1, Door:1 # custom note", "1234", 2, "Tree"));
    }

    @Test
    public void parsesOpaqueHexColoursAlongsidePresetsAndComments()
    {
        assertEquals(Map.of(
                "1234", colours(Color.MAGENTA, Color.MAGENTA),
                "tree", colours(Color.RED, Color.BLUE),
                "door", preset(2)),
                ObjectNameMarkerParser.parseMarkers("1234:#ff00ff, Tree : #FF0000 / #0000FF, Door:2 # notes"));
    }

    @Test
    public void eightDigitColoursUseTrailingAlphaIncludingTransparentAndOpaque()
    {
        assertEquals(Map.of(
                "1234", colours(new Color(255, 0, 255, 128), new Color(255, 0, 255, 128)),
                "tree", colours(new Color(0, 255, 0, 0), new Color(0, 0, 255, 255)),
                "door", colours(new Color(0, 0, 0, 0), Color.WHITE)),
                ObjectNameMarkerParser.parseMarkers("1234:#ff00ff80 #Tree\nTree:#00ff0000/#0000ffff, Door:#00000000/#ffffff"));
    }

    @Test
    public void commentsCanContainHexLookingTextWithoutCreatingMarkers()
    {
        assertEquals(Map.of("tree", colours(Color.RED, Color.RED)),
                ObjectNameMarkerParser.parseMarkers("# Door:#0000ff\nTree:#ff0000 # #00ff00, Door:2\n#1234:#ff00ff"));
        assertEquals(Map.of("tree", preset(1)), ObjectNameMarkerParser.parseMarkers("Tree #abcdef, Door:#ff00ff"));
    }

    @Test
    public void malformedHexColoursDoNotMatchTheIntendedObject()
    {
        for (String hex : Arrays.asList("#fff", "#12345", "#1234567", "#123456789", "#gg0000", "#ff0000/#bad"))
        {
            assertNull(hex, ObjectNameMarkerParser.parseMarkers("Tree:" + hex).get("tree"));
        }
    }

    @Test
    public void duplicateRulesAndIdPrecedenceWorkAcrossHexColoursAndPresets()
    {
        assertEquals(Map.of("tree", preset(2)), ObjectNameMarkerParser.parseMarkers("Tree:#ff00ff, Tree:2"));
        assertEquals(Map.of("tree", colours(Color.BLUE, Color.BLUE)),
                ObjectNameMarkerParser.parseMarkers("Tree:2, Tree:#0000ff"));
        assertEquals(colours(Color.MAGENTA, Color.MAGENTA), ObjectNameMarkerParser.findRule(
                ObjectNameMarkerParser.parseMarkers("Tree:2, 1234:#ff00ff"),
                new LinkedHashSet<>(Arrays.asList("1234", "tree"))));
    }

    @Test
    public void removingHexRulesPreservesOtherColoursAndRealComments()
    {
        assertEquals("Door:#00ff0033/#0000ff, Bank booth:2 #Tree",
                ObjectNameMarkerParser.removeMarker("1234:#ff00ff80, Door:#00ff0033/#0000ff, Bank booth:2 #Tree", "1234"));
        assertEquals("#Tree", ObjectNameMarkerParser.removeMarker("1234:#ff00ff80/#00ff00 #Tree", "1234"));
    }

    @Test
    public void assigningAPresetReplacesHexWithoutLosingCommentsOrOtherRules()
    {
        assertEquals("1234:1, Door:#00ff0050 #Tree",
                ObjectNameMarkerParser.setMarkerPreset("1234:#ff00ff80/#00ff00, Door:#00ff0050 #Tree", "1234", 1, "Tree"));
        assertEquals("Door:#00ff0050 # notes\n1234:3 #Tree",
                ObjectNameMarkerParser.setMarkerPreset("Door:#00ff0050 # notes", "1234", 3, "Tree"));
    }
}
