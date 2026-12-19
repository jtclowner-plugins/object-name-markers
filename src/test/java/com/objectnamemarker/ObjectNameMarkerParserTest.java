package com.objectnamemarker;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ObjectNameMarkerParserTest
{
    @Test
    public void acceptsNamesAndIdsTogetherWithCommentsAndLineBreaks()
    {
        assertEquals(
                Map.of("bank booth", 1, "123", 1, "456", 1),
                ObjectNameMarkerParser.parseMarkers(" BANK BOOTH, 123\n456 # comment\n123,, ")
        );
    }

    @Test
    public void parsesPresetSuffixesForNamesAndIds()
    {
        assertEquals(
                Map.of("bank booth", 3, "123", 2, "456", 1),
                ObjectNameMarkerParser.parseMarkers("Bank booth:3, 123 : 2\n456 # comment")
        );
    }

    @Test
    public void numericSuffixesNowSelectPresetsInsteadOfTileExpansion()
    {
        assertEquals(
                Map.of("bank booth", 2),
                ObjectNameMarkerParser.parseMarkers("Bank booth:1, Bank booth:2")
        );
    }

    @Test
    public void invalidNumericPresetSuffixesFallBackToOne()
    {
        assertEquals(
                Map.of("bank booth", 1, "tree", 1, "123", 1),
                ObjectNameMarkerParser.parseMarkers("Bank booth:0, Tree:-1, 123:999999999999999999999")
        );
    }

    @Test
    public void preservesColonsThatArePartOfAnObjectName()
    {
        assertEquals(
                Map.of("bank booth:custom", 1, "bank:booth", 2),
                ObjectNameMarkerParser.parseMarkers("Bank booth:custom, Bank:booth:2")
        );
    }

    @Test
    public void theLastDuplicateRuleWinsEvenWhenEarlierTextRepeats()
    {
        assertEquals(Map.of("tree", 1), ObjectNameMarkerParser.parseMarkers("Tree:1, Tree:2, Tree:1"));
        assertEquals(Map.of("tree", 1), ObjectNameMarkerParser.parseMarkers("Tree:1, Tree"));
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
                Integer.valueOf(2),
                ObjectNameMarkerParser.findPreset(
                        ObjectNameMarkerParser.parseMarkers("Tree:1, 123:2"),
                        new LinkedHashSet<>(Arrays.asList("123", "tree")))
        );
        assertNull(ObjectNameMarkerParser.findPreset(Map.of("tree", 1), Collections.singleton("door")));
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
}
