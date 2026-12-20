package com.objectnamemarker;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.events.MenuOpened;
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

    @Before
    public void setUp()
    {
        mocks = MockitoAnnotations.openMocks(this);
        rootMenu = menu();
        when(client.getMenu()).thenReturn(rootMenu);
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        definition = mock(ObjectComposition.class);
        when(definition.getName()).thenReturn("Tree");
        when(client.getObjectDefinition(1234)).thenReturn(definition);
    }

    @After
    public void tearDown() throws Exception
    {
        mocks.close();
    }

    @Test
    public void createsTwoCyanObjectRootsWithOnlyOneSubmenuLevel()
    {
        open(examine(1234, -1));
        assertEquals(2, rootMenu.getMenuEntries().length);
        for (String branch : new String[]{"Mark object by Name", "Mark object by ID"})
        {
            Menu choices = option(rootMenu, branch).getSubMenu();
            assertEquals(4, choices.getMenuEntries().length);
            for (String style : new String[]{"hull", "outline", "clickbox", "tile"})
            {
                assertEquals("Mark " + ColorUtil.wrapWithColorTag(style, Color.RED), option(choices, "Mark " + style).getOption());
                assertEquals("", option(choices, "Mark " + style).getTarget());
            }
            for (MenuEntry leaf : choices.getMenuEntries())
            {
                assertNull("The client renderer cannot open a second submenu level", leaf.getSubMenu());
                assertNotNull(leaf.onClick());
            }
            MenuEntry[] entries = choices.getMenuEntries();
            String[] displayed = new String[entries.length];
            for (int i = 0; i < entries.length; i++)
            {
                displayed[i] = Text.removeTags(entries[entries.length - 1 - i].getOption());
            }
            assertArrayEquals(new String[]{"Mark outline", "Mark tile", "Mark clickbox", "Mark hull"}, displayed);
        }
        assertEquals("<col=ffff>Tree", option(rootMenu, "Mark object by Name").getTarget());
        assertEquals("<col=ffff>Tree", option(rootMenu, "Mark object by ID").getTarget());
        assertEquals(ObjectNameMarkerPreset.ONE, config.markingPreset());
        assertTrue(config.shiftRightClickMenuOptions());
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
    public void everyHighlightUsesTheRememberedPresetForNamesAndIds()
    {
        Map<String, String> lists = Map.of(
                "hull", "hullObjectNames", "outline", "outlineObjectNames",
                "clickbox", "clickboxObjectNames", "tile", "tileObjectNames");
        for (ObjectNameMarkerPreset preset : ObjectNameMarkerPreset.values())
        {
            rootMenu = menu();
            when(client.getMenu()).thenReturn(rootMenu);
            when(config.markingPreset()).thenReturn(preset);
            open(examine(1234, -1));
            for (String branch : new String[]{"Mark object by Name", "Mark object by ID"})
            {
                String identifier = branch.equals("Mark object by Name") ? "Tree" : "1234";
                Menu styles = option(rootMenu, branch).getSubMenu();
                for (Map.Entry<String, String> list : lists.entrySet())
                {
                    click(option(styles, "Mark " + list.getKey()));
                    String marker = identifier + ":" + preset.getNumber() + (branch.equals("Mark object by ID") ? " #Tree" : "");
                    verify(configManager).setConfiguration("objectnamemarker", list.getValue(), marker);
                }
            }
        }
    }

    @Test
    public void markedObjectOnlyOffersDirectUnmarkAndNoMarkingMenus()
    {
        when(config.hullObjectNames()).thenReturn("Tree:2, Bank booth:3 # saved presets");
        when(config.preset2BorderColor()).thenReturn(Color.PINK);
        open(examine(1234, -1));
        assertEquals(1, rootMenu.getMenuEntries().length);
        MenuEntry unmark = option(rootMenu, "Unmark object");
        assertNull(unmark.getSubMenu());
        assertEquals("<col=ffff>Tree", unmark.getTarget());

        click(unmark);
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Bank booth:3 # saved presets");
    }

    @Test
    public void menuColoursFollowTheSelectedPresetSwatch()
    {
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.THREE);
        when(config.preset3BorderColor()).thenReturn(Color.CYAN);
        open(examine(1234, -1));
        Menu styles = option(rootMenu, "Mark object by ID").getSubMenu();
        for (String style : new String[]{"hull", "outline", "clickbox", "tile"})
        {
            assertEquals("Mark " + ColorUtil.wrapWithColorTag(style, Color.CYAN), option(styles, "Mark " + style).getOption());
            assertEquals("", option(styles, "Mark " + style).getTarget());
        }
    }

    @Test
    public void markingReadsTheLatestConfigAndKeepsCommentsAndPresets()
    {
        open(examine(1234, -1));
        Menu styles = option(rootMenu, "Mark object by Name").getSubMenu();
        when(config.tileObjectNames()).thenReturn("Bank booth:2 # added after opening the menu");
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.TWO);

        click(option(styles, "Mark tile"));
        verify(configManager).setConfiguration("objectnamemarker", "tileObjectNames",
                "Bank booth:2 # added after opening the menu\nTree:2");
    }

    @Test
    public void changingPresetReplacesTheExistingRuleInPlace()
    {
        open(examine(1234, -1));
        Menu styles = option(rootMenu, "Mark object by Name").getSubMenu();
        when(config.hullObjectNames()).thenReturn("Tree:1, Bank booth:3 # saved presets");
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.TWO);

        click(option(styles, "Mark hull"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Tree:2, Bank booth:3 # saved presets");
    }

    @Test
    public void presetOneIsStoredExplicitlyWhenItReplacesANewerConfigEntry()
    {
        open(examine(1234, -1));
        Menu styles = option(rootMenu, "Mark object by ID").getSubMenu();
        when(config.clickboxObjectNames()).thenReturn("Bank booth:2, 1234:3 # saved presets");

        click(option(styles, "Mark clickbox"));
        verify(configManager).setConfiguration("objectnamemarker", "clickboxObjectNames", "Bank booth:2, 1234:1 # saved presets");
    }

    @Test
    public void selectingTheCurrentPresetDoesNotRewriteOrDuplicateTheEntry()
    {
        open(examine(1234, -1));
        Menu styles = option(rootMenu, "Mark object by Name").getSubMenu();
        when(config.outlineObjectNames()).thenReturn("TREE:2 # keep this");
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.TWO);

        click(option(styles, "Mark outline"));
        verify(configManager, never()).setConfiguration(anyString(), anyString(), anyString());
    }

    @Test
    public void unnamedObjectsCanStillBeMarkedById()
    {
        when(definition.getName()).thenReturn("null");
        open(examine(1234, -1));
        assertEquals(1, rootMenu.getMenuEntries().length);
        assertEquals("Mark object by ID", option(rootMenu, "Mark object by ID").getOption());
    }

    @Test
    public void duplicateEntriesAreSkippedButDifferentWorldViewsRemainSeparate()
    {
        MenuEntry first = examine(1234, -1);
        open(first, first, examine(1234, 42));
        assertEquals(4, rootMenu.getMenuEntries().length);
        verify(rootMenu.getMenuEntries()[0]).setWorldViewId(-1);
        verify(rootMenu.getMenuEntries()[1]).setWorldViewId(-1);
        verify(rootMenu.getMenuEntries()[2]).setWorldViewId(42);
        verify(rootMenu.getMenuEntries()[3]).setWorldViewId(42);
    }

    @Test
    public void lootChestUsesItsCyanNameInBothRootsButSavesTheIdForIdChoices()
    {
        ObjectComposition chestDefinition = mock(ObjectComposition.class);
        when(chestDefinition.getName()).thenReturn("Loot Chest");
        when(client.getObjectDefinition(43468)).thenReturn(chestDefinition);
        MenuEntry chest = examine(43468, -1);
        when(chest.getTarget()).thenReturn("<col=ffff>Loot Chest");
        open(chest);

        assertEquals("<col=ffff>Loot Chest", option(rootMenu, "Mark object by Name").getTarget());
        MenuEntry byId = option(rootMenu, "Mark object by ID");
        assertEquals("<col=ffff>Loot Chest", byId.getTarget());
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.TWO);
        click(option(byId.getSubMenu(), "Mark clickbox"));
        verify(configManager).setConfiguration("objectnamemarker", "clickboxObjectNames", "43468:2 #Loot Chest");
    }

    @Test
    public void unmarkRemovesMatchingNamesAndIdsFromEveryHighlightList()
    {
        when(config.hullObjectNames()).thenReturn("Tree:2, Bank booth:1");
        when(config.outlineObjectNames()).thenReturn("1234:3, Door");
        when(config.clickboxObjectNames()).thenReturn("TREE # keep comment");
        when(config.tileObjectNames()).thenReturn("1234, Flowers:2");
        open(examine(1234, -1));

        assertEquals(1, rootMenu.getMenuEntries().length);
        click(option(rootMenu, "Unmark object"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Bank booth:1");
        verify(configManager).setConfiguration("objectnamemarker", "outlineObjectNames", "Door");
        verify(configManager).setConfiguration("objectnamemarker", "clickboxObjectNames", "# keep comment");
        verify(configManager).setConfiguration("objectnamemarker", "tileObjectNames", "Flowers:2");
    }

    @Test
    public void defaultColourIdMarksAlsoOfferOnlyUnmark()
    {
        when(config.outlineObjectNames()).thenReturn("1234");
        open(examine(1234, -1));

        assertEquals(1, rootMenu.getMenuEntries().length);
        click(option(rootMenu, "Unmark object"));
        verify(configManager).setConfiguration("objectnamemarker", "outlineObjectNames", "");
    }

    @Test
    public void inlineColourMarksOfferOnlyUnmarkAndKeepOtherColoursAndComments()
    {
        when(config.hullObjectNames()).thenReturn("Tree:#ff00ff80, Bank booth:#00ff0033/#ffffff # notes");
        when(config.outlineObjectNames()).thenReturn("1234:#0000ff #Tree");
        when(config.clickboxObjectNames()).thenReturn("TREE:#ff000000/#ffffff50 # keep comment");
        when(config.tileObjectNames()).thenReturn("1234:#ffff00ff, Flowers:2");
        open(examine(1234, -1));

        assertEquals(1, rootMenu.getMenuEntries().length);
        assertNull(option(rootMenu, "Unmark object").getSubMenu());
        click(option(rootMenu, "Unmark object"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "Bank booth:#00ff0033/#ffffff # notes");
        verify(configManager).setConfiguration("objectnamemarker", "outlineObjectNames", "#Tree");
        verify(configManager).setConfiguration("objectnamemarker", "clickboxObjectNames", "# keep comment");
        verify(configManager).setConfiguration("objectnamemarker", "tileObjectNames", "Flowers:2");
    }

    @Test
    public void markingCanReplaceANewInlineColourRuleWithoutDamagingAdjacentColours()
    {
        open(examine(1234, -1));
        Menu styles = option(rootMenu, "Mark object by ID").getSubMenu();
        when(config.clickboxObjectNames()).thenReturn("1234:#ff00ff80, Door:#00ff0033 # custom note");
        click(option(styles, "Mark clickbox"));
        verify(configManager).setConfiguration("objectnamemarker", "clickboxObjectNames", "1234:1, Door:#00ff0033 # custom note");
    }

    @Test
    public void unmarkLeavesOtherPluginsMenuEntriesUntouched()
    {
        MenuEntry builtin = rootMenu.createMenuEntry(-1).setOption("Mark object").setTarget("<col=ffff>Tree");
        when(builtin.getType()).thenReturn(MenuAction.RUNELITE);
        when(config.outlineObjectNames()).thenReturn("1234");
        open(examine(1234, -1), builtin);

        assertEquals(2, rootMenu.getMenuEntries().length);
        assertSame(builtin, option(rootMenu, "Mark object"));
        assertNull(option(rootMenu, "Unmark object").getSubMenu());
    }

    @Test
    public void baseIdMarksAreDetectedAndRemovedWhenExamineUsesATransformedId()
    {
        GameObject object = mock(GameObject.class);
        when(object.getId()).thenReturn(100);
        ObjectComposition baseDefinition = mock(ObjectComposition.class);
        when(client.getObjectDefinition(100)).thenReturn(baseDefinition);
        when(baseDefinition.getImpostor()).thenReturn(definition);
        when(definition.getId()).thenReturn(1234);
        WorldView worldView = mock(WorldView.class);
        Scene scene = mock(Scene.class);
        Tile tile = mock(Tile.class);
        Tile[][][] tiles = new Tile[1][11][21];
        tiles[0][10][20] = tile;
        when(tile.getGameObjects()).thenReturn(new GameObject[]{object});
        when(client.getWorldView(42)).thenReturn(worldView);
        when(worldView.getScene()).thenReturn(scene);
        when(scene.getTiles()).thenReturn(tiles);
        when(config.hullObjectNames()).thenReturn("100:1 # base");
        open(examine(1234, 42));

        assertEquals(1, rootMenu.getMenuEntries().length);
        click(option(rootMenu, "Unmark object"));
        verify(configManager).setConfiguration("objectnamemarker", "hullObjectNames", "# base");
        verify(configManager, never()).setConfiguration(eq("objectnamemarker"), eq("tileObjectNames"), anyString());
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
