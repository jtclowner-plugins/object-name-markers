package com.objectnamemarker;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GroundObject;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.Text;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ObjectNameMarkerMenuTest
{
    @Mock
    private Client client;

    @Mock
    private ConfigManager configManager;

    @Mock(answer = Answers.CALLS_REAL_METHODS)
    private ObjectNameMarkerConfig config;

    @InjectMocks
    private ObjectNameMarkerPlugin plugin;

    private AutoCloseable mocks;
    private Menu rootMenu;
    private ObjectComposition definition;
    private WorldView worldView;
    private Scene scene;

    @Before
    public void setUp()
    {
        mocks = MockitoAnnotations.openMocks(this);
        rootMenu = menu();
        when(client.getMenu()).thenReturn(rootMenu);
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        definition = mock(ObjectComposition.class);
        when(definition.getName()).thenReturn("Tree");
        when(definition.getId()).thenReturn(1234);
        when(client.getObjectDefinition(1234)).thenReturn(definition);
        worldView = mock(WorldView.class);
        scene = mock(Scene.class);
        when(worldView.getScene()).thenReturn(scene);
        when(worldView.getId()).thenReturn(-1);
        when(client.getWorldView(-1)).thenReturn(worldView);
        when(scene.getTiles()).thenReturn(new Tile[0][][]);
        atRegion(12850);
    }

    @After
    public void tearDown() throws Exception
    {
        mocks.close();
    }

    @Test
    public void createsOnlyTheCyanNameRootWithOneSubmenuLevel()
    {
        open(examine(1234, -1));
        assertEquals(1, rootMenu.getMenuEntries().length);
        MenuEntry root = option(rootMenu, "Mark object by Name");
        assertEquals("<col=ffff>Tree", root.getTarget());
        Menu choices = root.getSubMenu();
        assertEquals(4, choices.getMenuEntries().length);
        for (String style : new String[]{"hull", "outline", "clickbox", "tile"})
        {
            MenuEntry leaf = option(choices, "Mark " + style);
            assertEquals("Mark " + ColorUtil.wrapWithColorTag(style, Color.RED), leaf.getOption());
            assertEquals("", leaf.getTarget());
            assertNull("A second submenu level is unsupported by the client", leaf.getSubMenu());
            assertNotNull(leaf.onClick());
        }
        MenuEntry[] entries = choices.getMenuEntries();
        String[] displayed = new String[entries.length];
        for (int i = 0; i < entries.length; i++)
        {
            displayed[i] = Text.removeTags(entries[entries.length - 1 - i].getOption());
        }
        assertArrayEquals(new String[]{"Mark outline", "Mark tile", "Mark clickbox", "Mark hull"}, displayed);
        assertEquals(ObjectNameMarkerPreset.ONE, config.markingPreset());
        assertTrue(config.shiftRightClickMenuOptions());
        assertFalse(config.includeAreaWhenMarking());
    }

    @Test
    public void requiresShiftAndEnabledConfigAndAnObjectMenuEntry()
    {
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(false);
        open(examine(1234, -1));
        assertEquals(0, rootMenu.getMenuEntries().length);
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        when(config.shiftRightClickMenuOptions()).thenReturn(false);
        open(examine(1234, -1));
        assertEquals(0, rootMenu.getMenuEntries().length);
        when(config.shiftRightClickMenuOptions()).thenReturn(true);
        MenuEntry npc = examine(1234, -1);
        when(npc.getType()).thenReturn(MenuAction.EXAMINE_NPC);
        open(npc);
        assertEquals(0, rootMenu.getMenuEntries().length);
    }

    @Test
    public void everyHighlightUsesTheSelectedPresetWithOrWithoutAnArea()
    {
        Map<String, String> lists = Map.of(
                "hull", "hullObjectNames", "outline", "outlineObjectNames",
                "clickbox", "clickboxObjectNames", "tile", "tileObjectNames");
        for (boolean scoped : new boolean[]{false, true})
        {
            when(config.includeAreaWhenMarking()).thenReturn(scoped);
            for (ObjectNameMarkerPreset preset : ObjectNameMarkerPreset.values())
            {
                freshMenu();
                when(config.markingPreset()).thenReturn(preset);
                open(examine(1234, -1));
                Menu choices = option(rootMenu, "Mark object by Name").getSubMenu();
                for (Map.Entry<String, String> list : lists.entrySet())
                {
                    click(option(choices, "Mark " + list.getKey()));
                    verify(configManager).setConfiguration("objectnamemarker", list.getValue(),
                            "Tree" + (scoped ? "@Lumbridge" : "") + ":" + preset.getNumber());
                }
            }
        }
    }

    @Test
    public void areaMarkingAppendsTheCanonicalNameWithoutChangingMenuText()
    {
        atRegion(14650);
        when(definition.getName()).thenReturn("Mushroom");
        when(config.includeAreaWhenMarking()).thenReturn(true);
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.TWO);
        MenuEntry source = examine(1234, -1);
        when(source.getTarget()).thenReturn("<col=ffff>Mushroom");
        open(source);
        assertEquals(1, rootMenu.getMenuEntries().length);
        MenuEntry root = option(rootMenu, "Mark object by Name");
        assertEquals("<col=ffff>Mushroom", root.getTarget());
        assertEquals(4, root.getSubMenu().getMenuEntries().length);
        click(option(root.getSubMenu(), "Mark hull"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Mushroom@Fossil Island:2");
    }

    @Test
    public void unknownAreasSilentlyCreateGlobalRules()
    {
        atRegion(0);
        when(config.includeAreaWhenMarking()).thenReturn(true);
        open(examine(1234, -1));
        assertEquals(1, rootMenu.getMenuEntries().length);
        MenuEntry root = option(rootMenu, "Mark object by Name");
        assertEquals("<col=ffff>Tree", root.getTarget());
        click(option(root.getSubMenu(), "Mark tile"));
        verify(configManager).setConfiguration("objectnamemarker", "tileObjectNames", "Tree:1");
    }

    @Test
    public void missingWorldViewsAlsoFallBackToGlobalRules()
    {
        when(client.getWorldView(-1)).thenReturn(null);
        when(config.includeAreaWhenMarking()).thenReturn(true);
        open(examine(1234, -1));
        click(option(option(rootMenu, "Mark object by Name").getSubMenu(), "Mark outline"));
        verify(configManager).setConfiguration("objectnamemarker", "outlineObjectNames", "Tree:1");
    }

    @Test
    public void unusableNamesCannotBeMarkedThroughIds()
    {
        for (String name : Arrays.asList(null, "null", "", " ", "1234"))
        {
            freshMenu();
            when(definition.getName()).thenReturn(name);
            open(examine(1234, -1));
            assertEquals(0, rootMenu.getMenuEntries().length);
        }
    }

    @Test
    public void numericIdRulesDoNotTurnAnObjectIntoAMarkedObject()
    {
        when(config.hullObjectNames()).thenReturn("1234");
        when(config.outlineObjectNames()).thenReturn("1234:2");
        when(config.tileObjectNames()).thenReturn("1234@Lumbridge:3");
        when(config.clickboxObjectNames()).thenReturn("1234:#ff00ff80");
        open(examine(1234, -1));
        assertEquals(1, rootMenu.getMenuEntries().length);
        click(option(option(rootMenu, "Mark object by Name").getSubMenu(), "Mark hull"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "1234\nTree:1");
    }

    @Test
    public void globalMarksOnlyOfferDirectUnmark()
    {
        when(config.hullObjectNames()).thenReturn("Tree:2, Bank booth:3 # saved presets");
        open(examine(1234, -1));
        assertEquals(1, rootMenu.getMenuEntries().length);
        MenuEntry unmark = option(rootMenu, "Unmark object");
        assertNull(unmark.getSubMenu());
        assertEquals("<col=ffff>Tree", unmark.getTarget());
        click(unmark);
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Bank booth:3 # saved presets");
    }

    @Test
    public void areaMarksAreDetectedEvenWhenTheToggleIsOff()
    {
        when(config.hullObjectNames()).thenReturn("Tree@Lumbridge:#ff00ff80, Tree@Fossil Island:2 # keep");
        open(examine(1234, -1));
        assertEquals(1, rootMenu.getMenuEntries().length);
        click(option(rootMenu, "Unmark object"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Tree@Fossil Island:2 # keep");
    }

    @Test
    public void rulesForOtherAreasDoNotHideTheMarkingMenu()
    {
        when(config.hullObjectNames()).thenReturn("Tree@Fossil Island:2");
        when(config.includeAreaWhenMarking()).thenReturn(true);
        open(examine(1234, -1));
        click(option(option(rootMenu, "Mark object by Name").getSubMenu(), "Mark hull"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Tree@Fossil Island:2\nTree@Lumbridge:1");
    }

    @Test
    public void menuColoursFollowTheSelectedPresetWithoutShowingThePresetOrArea()
    {
        when(config.includeAreaWhenMarking()).thenReturn(true);
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.THREE);
        when(config.preset3BorderColor()).thenReturn(Color.CYAN);
        open(examine(1234, -1));
        Menu choices = option(rootMenu, "Mark object by Name").getSubMenu();
        for (String style : new String[]{"hull", "outline", "clickbox", "tile"})
        {
            assertEquals("Mark " + ColorUtil.wrapWithColorTag(style, Color.CYAN), option(choices, "Mark " + style).getOption());
            assertEquals("", option(choices, "Mark " + style).getTarget());
        }
    }

    @Test
    public void markingReadsTheLatestPresetToggleAndList()
    {
        open(examine(1234, -1));
        Menu choices = option(rootMenu, "Mark object by Name").getSubMenu();
        when(config.tileObjectNames()).thenReturn("Bank booth:2 # added after opening");
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.TWO);
        when(config.includeAreaWhenMarking()).thenReturn(true);
        click(option(choices, "Mark tile"));
        verify(configManager).setConfiguration("objectnamemarker", "tileObjectNames", "Bank booth:2 # added after opening\nTree@Lumbridge:2");
    }

    @Test
    public void markingCanReplaceANewerInlineRuleWithoutDamagingOtherAreas()
    {
        when(config.includeAreaWhenMarking()).thenReturn(true);
        open(examine(1234, -1));
        Menu choices = option(rootMenu, "Mark object by Name").getSubMenu();
        when(config.clickboxObjectNames()).thenReturn("Tree@Lumbridge:#ff00ff80, Tree@Fossil Island:#00ff0033 # notes");
        click(option(choices, "Mark clickbox"));
        verify(configManager).setConfiguration("objectnamemarker", "clickboxObjectNames",
                "Tree@Lumbridge:1, Tree@Fossil Island:#00ff0033 # notes");
    }

    @Test
    public void selectingTheCurrentPresetDoesNotRewriteTheEntry()
    {
        open(examine(1234, -1));
        Menu choices = option(rootMenu, "Mark object by Name").getSubMenu();
        when(config.outlineObjectNames()).thenReturn("TREE:2 # keep this");
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.TWO);
        click(option(choices, "Mark outline"));
        verify(configManager, never()).setConfiguration(anyString(), anyString(), anyString());
    }

    @Test
    public void unmarkRemovesApplicableGlobalAndAreaRulesButPreservesOtherAreas()
    {
        when(config.hullObjectNames()).thenReturn("Tree:1, Tree@Lumbridge:2, Tree@Fossil Island:3, Bank booth:#00ff0033 # keep");
        when(config.outlineObjectNames()).thenReturn("Tree@Lumbridge:#0000ff # notes");
        when(config.clickboxObjectNames()).thenReturn("TREE:#ff000000/#ffffff50 # keep comment");
        when(config.tileObjectNames()).thenReturn("Tree@Lumbridge:3, Flowers:2");
        open(examine(1234, -1));
        assertEquals(1, rootMenu.getMenuEntries().length);
        click(option(rootMenu, "Unmark object"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Tree@Fossil Island:3, Bank booth:#00ff0033 # keep");
        verify(configManager).setConfiguration("objectnamemarker", "outlineObjectNames", "# notes");
        verify(configManager).setConfiguration("objectnamemarker", "clickboxObjectNames", "# keep comment");
        verify(configManager).setConfiguration("objectnamemarker", "tileObjectNames", "Flowers:2");
    }

    @Test
    public void unmarkLeavesOtherPluginsMenuEntriesUntouched()
    {
        MenuEntry builtin = rootMenu.createMenuEntry(-1).setOption("Mark object").setTarget("<col=ffff>Tree");
        when(builtin.getType()).thenReturn(MenuAction.RUNELITE);
        when(config.outlineObjectNames()).thenReturn("Tree@Lumbridge");
        open(examine(1234, -1), builtin);
        assertEquals(2, rootMenu.getMenuEntries().length);
        assertSame(builtin, option(rootMenu, "Mark object"));
        assertNull(option(rootMenu, "Unmark object").getSubMenu());
    }

    @Test
    public void duplicateEntriesAreSkippedButWorldViewsRemainSeparate()
    {
        when(client.getWorldView(42)).thenReturn(worldView);
        MenuEntry first = examine(1234, -1);
        open(first, first, examine(1234, 42));
        assertEquals(2, rootMenu.getMenuEntries().length);
        verify(rootMenu.getMenuEntries()[0]).setWorldViewId(-1);
        verify(rootMenu.getMenuEntries()[1]).setWorldViewId(42);
    }

    @Test
    public void areaLookupUsesEachObjectTypesAnchorRatherThanTheClickedTile()
    {
        when(config.includeAreaWhenMarking()).thenReturn(true);
        for (Class<? extends TileObject> type : Arrays.asList(GameObject.class, WallObject.class, DecorativeObject.class, GroundObject.class))
        {
            freshMenu();
            TileObject object = mock(type);
            when(object.getId()).thenReturn(1234);
            when(object.getWorldView()).thenReturn(worldView);
            when(object.getWorldLocation()).thenReturn(new WorldPoint(3650, 3716, 0));
            Tile tile = mock(Tile.class);
            if (object instanceof GameObject)
            {
                when(tile.getGameObjects()).thenReturn(new GameObject[]{(GameObject) object});
            }
            else if (object instanceof WallObject)
            {
                when(tile.getWallObject()).thenReturn((WallObject) object);
            }
            else if (object instanceof DecorativeObject)
            {
                when(tile.getDecorativeObject()).thenReturn((DecorativeObject) object);
            }
            else
            {
                when(tile.getGroundObject()).thenReturn((GroundObject) object);
            }
            Tile[][][] tiles = new Tile[1][11][21];
            tiles[0][10][20] = tile;
            when(scene.getTiles()).thenReturn(tiles);
            open(examine(1234, -1));
            click(option(option(rootMenu, "Mark object by Name").getSubMenu(), "Mark tile"));
        }
        verify(configManager, org.mockito.Mockito.times(4)).setConfiguration(
                "objectnamemarker", "tileObjectNames", "Tree@Fossil Island:1");
    }

    @Test
    public void transformedExamineIdsOnlyLocateTheObjectAndAreNeverStored()
    {
        when(config.includeAreaWhenMarking()).thenReturn(true);
        GameObject object = mock(GameObject.class);
        when(object.getId()).thenReturn(100);
        when(object.getWorldView()).thenReturn(worldView);
        when(object.getWorldLocation()).thenReturn(new WorldPoint(3650, 3716, 0));
        ObjectComposition base = mock(ObjectComposition.class);
        when(client.getObjectDefinition(100)).thenReturn(base);
        when(base.getImpostor()).thenReturn(definition);
        Tile tile = mock(Tile.class);
        when(tile.getGameObjects()).thenReturn(new GameObject[]{object});
        Tile[][][] tiles = new Tile[1][11][21];
        tiles[0][10][20] = tile;
        when(scene.getTiles()).thenReturn(tiles);
        open(examine(1234, -1));
        click(option(option(rootMenu, "Mark object by Name").getSubMenu(), "Mark hull"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Tree@Fossil Island:1");
    }

    @Test
    public void instancedMenuMarksUseTheTemplateArea()
    {
        when(config.includeAreaWhenMarking()).thenReturn(true);
        when(scene.isInstance()).thenReturn(true);
        int[][][] chunks = new int[4][13][13];
        chunks[0][1][2] = (456 << 14) | (464 << 3) | (3 << 1) | (2 << 24);
        when(scene.getInstanceTemplateChunks()).thenReturn(chunks);
        open(examine(1234, -1));
        click(option(option(rootMenu, "Mark object by Name").getSubMenu(), "Mark outline"));
        verify(configManager).setConfiguration("objectnamemarker", "outlineObjectNames", "Tree@Fossil Island:1");
    }

    @Test
    public void missingOrInvalidInstanceTemplatesSilentlyCreateGlobalRules()
    {
        when(config.includeAreaWhenMarking()).thenReturn(true);
        when(scene.isInstance()).thenReturn(true);
        int[][][] missing = new int[4][13][13];
        missing[0][1][2] = -1;
        for (int[][][] chunks : Arrays.asList(null, new int[0][][], new int[4][][], missing))
        {
            freshMenu();
            when(scene.getInstanceTemplateChunks()).thenReturn(chunks);
            open(examine(1234, -1));
            click(option(option(rootMenu, "Mark object by Name").getSubMenu(), "Mark hull"));
        }
        verify(configManager, org.mockito.Mockito.times(4)).setConfiguration(
                "objectnamemarker", "hullObjectNames", "Tree:1");
    }

    @Test
    public void invalidScenePositionsSilentlyCreateGlobalRules()
    {
        when(config.includeAreaWhenMarking()).thenReturn(true);
        MenuEntry entry = examine(1234, -1);
        when(entry.getParam0()).thenReturn(-1);
        open(entry);
        click(option(option(rootMenu, "Mark object by Name").getSubMenu(), "Mark hull"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Tree:1");
    }

    private void atRegion(int region)
    {
        when(worldView.getBaseX()).thenReturn((region >> 8) * 64 - 10);
        when(worldView.getBaseY()).thenReturn((region & 255) * 64 - 20);
    }

    private void freshMenu()
    {
        rootMenu = menu();
        when(client.getMenu()).thenReturn(rootMenu);
    }

    private void open(MenuEntry... entries)
    {
        MenuOpened event = new MenuOpened();
        event.setMenuEntries(entries);
        plugin.onMenuOpened(event);
    }

    private MenuEntry examine(int id, int worldView)
    {
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getType()).thenReturn(MenuAction.EXAMINE_OBJECT);
        when(entry.getIdentifier()).thenReturn(id);
        when(entry.getWorldViewId()).thenReturn(worldView);
        when(entry.getTarget()).thenReturn("<col=ffff>Tree");
        when(entry.getParam0()).thenReturn(10);
        when(entry.getParam1()).thenReturn(20);
        return entry;
    }

    private MenuEntry option(Menu menu, String label)
    {
        for (MenuEntry entry : menu.getMenuEntries())
        {
            if (label.equals(Text.removeTags(entry.getOption())))
            {
                return entry;
            }
        }
        throw new AssertionError("Missing menu option: " + label);
    }

    private void click(MenuEntry entry)
    {
        entry.onClick().accept(entry);
    }

    private Menu menu()
    {
        return menu(0);
    }

    private Menu menu(int depth)
    {
        Menu menu = mock(Menu.class);
        List<MenuEntry> entries = new ArrayList<>();
        when(menu.getMenuEntries()).thenAnswer(invocation -> entries.toArray(new MenuEntry[0]));
        when(menu.createMenuEntry(anyInt())).thenAnswer(invocation ->
        {
            MenuEntry entry = mock(MenuEntry.class, RETURNS_SELF);
            AtomicReference<String> option = new AtomicReference<>("");
            AtomicReference<String> target = new AtomicReference<>("");
            AtomicReference<Menu> submenu = new AtomicReference<>();
            AtomicReference<Consumer<MenuEntry>> callback = new AtomicReference<>();
            when(entry.setOption(anyString())).thenAnswer(call -> { option.set(call.getArgument(0)); return entry; });
            when(entry.setTarget(anyString())).thenAnswer(call -> { target.set(call.getArgument(0)); return entry; });
            when(entry.getOption()).thenAnswer(call -> option.get());
            when(entry.getTarget()).thenAnswer(call -> target.get());
            when(entry.createSubMenu()).thenAnswer(call ->
            {
                // The installed client asserts that a submenu's parent is the root menu.
                if (depth != 0)
                {
                    throw new AssertionError("Submenu parent must be the root menu");
                }
                submenu.set(menu(depth + 1));
                return submenu.get();
            });
            when(entry.getSubMenu()).thenAnswer(call -> submenu.get());
            when(entry.onClick(any())).thenAnswer(call -> { callback.set(call.getArgument(0)); return entry; });
            when(entry.onClick()).thenAnswer(call -> callback.get());
            int index = invocation.getArgument(0);
            entries.add(index < 0 ? entries.size() + index + 1 : index, entry);
            return entry;
        });
        return menu;
    }
}
