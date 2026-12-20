package com.objectnamemarker;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import net.runelite.api.Constants;
import net.runelite.api.Client;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.Perspective;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ObjectNameMarkerTest
{
    private static final WorldPoint PLAYER_LOCATION = new WorldPoint(3200, 3200, 0);
    private static final Color DEFAULT_FILL_COLOR = new Color(40, 80, 120, 128);
    private static final Color DEFAULT_BORDER_COLOR = Color.MAGENTA;

    @Mock
    private Client client;

    @Mock
    private ClientThread clientThread;

    @Mock
    private OverlayManager overlayManager;

    @Mock
    private ObjectNameMarkerOverlay registeredOverlay;

    @InjectMocks
    private ObjectNameMarkerPlugin plugin;

    @Mock(answer = Answers.CALLS_REAL_METHODS)
    private ObjectNameMarkerConfig config;

    private AutoCloseable mocks;
    private ObjectNameMarkerOverlay overlay;
    private ModelOutlineRenderer modelOutlineRenderer;
    private Scene scene;

    @Before
    public void setUp() throws Exception
    {
        mocks = MockitoAnnotations.openMocks(this);

        Constructor<ObjectNameMarkerOverlay> constructor = ObjectNameMarkerOverlay.class.getDeclaredConstructor(
                Client.class, ObjectNameMarkerPlugin.class, ObjectNameMarkerConfig.class, ModelOutlineRenderer.class);
        constructor.setAccessible(true);
        modelOutlineRenderer = mock(ModelOutlineRenderer.class);
        overlay = constructor.newInstance(client, plugin, config, modelOutlineRenderer);

        Player player = mock(Player.class);
        when(player.getWorldLocation()).thenReturn(PLAYER_LOCATION);
        when(client.getLocalPlayer()).thenReturn(player);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        scene = mock(Scene.class);
        when(client.getScene()).thenReturn(scene);
        when(scene.getTiles()).thenReturn(new Tile[0][][]);
        when(config.preset1FillColor()).thenReturn(DEFAULT_FILL_COLOR);
        when(config.preset1BorderColor()).thenReturn(DEFAULT_BORDER_COLOR);
        when(config.borderThickness()).thenReturn(4);
        doAnswer(invocation ->
        {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(clientThread).invokeLater(any(Runnable.class));
    }

    @After
    public void tearDown() throws Exception
    {
        mocks.close();
    }

    @Test
    public void clickboxOnlyConfigurationFindsAllObjectTypesOnStartup()
    {
        GameObject game = object(GameObject.class, 1, "Bank booth", 0);
        WallObject wall = object(WallObject.class, 2, "Door", 0);
        DecorativeObject decoration = object(DecorativeObject.class, 3, "Sign", 0);
        GroundObject ground = object(GroundObject.class, 4, "Flowers", 0);
        Tile tile = mock(Tile.class);
        when(tile.getGameObjects()).thenReturn(new GameObject[]{game});
        when(tile.getWallObject()).thenReturn(wall);
        when(tile.getDecorativeObject()).thenReturn(decoration);
        when(tile.getGroundObject()).thenReturn(ground);
        when(scene.getTiles()).thenReturn(new Tile[][][]{{{tile}}});
        when(config.clickboxObjectNames()).thenReturn(" BANK BOOTH, Door # comment\nSign, Flowers");

        plugin.startUp();

        assertEquals(4, plugin.getObjects().size());
        assertTrue(plugin.getObjects().containsAll(Arrays.asList(game, wall, decoration, ground)));
        plugin.shutDown();
        assertTrue(plugin.getObjects().isEmpty());
        assertTrue(plugin.getClickboxMarkers().isEmpty());
    }

    @Test
    public void configChangesAndSpawnEventsUpdateClickboxOnlyMarkers()
    {
        GameObject booth = object(GameObject.class, 1, "Bank booth", 0);
        GameObject tree = object(GameObject.class, 2, "Tree", 0);
        configureClickboxes("Bank booth");
        GameObjectSpawned spawned = new GameObjectSpawned();
        spawned.setGameObject(booth);
        plugin.onGameObjectSpawned(spawned);
        spawned.setGameObject(tree);
        plugin.onGameObjectSpawned(spawned);
        assertEquals(Collections.singleton(booth), plugin.getObjects());

        Tile tile = mock(Tile.class);
        when(tile.getGameObjects()).thenReturn(new GameObject[]{booth, tree});
        when(scene.getTiles()).thenReturn(new Tile[][][]{{{tile}}});
        configureClickboxes("Tree");
        assertEquals(Collections.singleton(tree), plugin.getObjects());

        GameObjectDespawned despawned = new GameObjectDespawned();
        despawned.setGameObject(tree);
        plugin.onGameObjectDespawned(despawned);
        assertTrue(plugin.getObjects().isEmpty());
        configureClickboxes("");
        assertTrue(plugin.getObjects().isEmpty());
        assertTrue(plugin.getClickboxMarkers().isEmpty());
    }

    @Test
    public void rendersExactClickboxWithConfiguredColourAndBorderForAllObjectTypes()
    {
        configureClickboxes("Bank booth");
        for (Class<? extends TileObject> type : Arrays.asList(
                GameObject.class, WallObject.class, DecorativeObject.class, GroundObject.class))
        {
            TileObject object = object(type, 1, "Bank booth", 0);
            Area clickbox = new Area(new Rectangle(10, 10, 30, 30));
            clickbox.subtract(new Area(new Rectangle(20, 20, 10, 10)));
            when(object.getClickbox()).thenReturn(clickbox);
            plugin.getObjects().clear();
            plugin.getObjects().add(object);

            BufferedImage image = render();

            assertEquals(DEFAULT_FILL_COLOR.getRGB(), image.getRGB(15, 15));
            assertEquals("Clickbox holes must stay clear", 0, image.getRGB(25, 25));
            assertEquals("Configured border extends outside the shape", DEFAULT_BORDER_COLOR.getRGB(), image.getRGB(8, 15));
            assertEquals(0, image.getRGB(5, 5));
        }
    }

    @Test
    public void ignoresMissingClickboxesAndDisabledNames()
    {
        GameObject booth = object(GameObject.class, 1, "Bank booth", 0);
        configureClickboxes("Bank booth");
        plugin.getObjects().add(booth);
        assertEquals(0, render().getRGB(15, 15));

        plugin.getClickboxMarkers().clear();
        when(booth.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));
        assertEquals(0, render().getRGB(15, 15));
    }

    @Test
    public void clickboxesRespectDistanceAndNearestObjectLimit()
    {
        configureClickboxes("Bank booth");
        when(config.renderDistance()).thenReturn(5);
        GameObject distant = object(GameObject.class, 1, "Bank booth", 6);
        plugin.getObjects().add(distant);
        render();
        verify(distant, never()).getClickbox();

        when(config.maxHighlightedObjects()).thenReturn(1);
        GameObject nearest = object(GameObject.class, 2, "Bank booth", 1);
        GameObject farther = object(GameObject.class, 3, "Bank booth", 2);
        when(nearest.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));
        plugin.getObjects().addAll(Arrays.asList(nearest, farther));
        assertEquals(DEFAULT_FILL_COLOR.getRGB(), render().getRGB(15, 15));
        verify(nearest).getClickbox();
        verify(farther, never()).getClickbox();
    }

    @Test
    public void numericIdsDoNotTrackAnyObjectTypesInAnyHighlightList()
    {
        GameObject game = object(GameObject.class, 1, "Tree", 0);
        WallObject wall = object(WallObject.class, 2, "Door", 0);
        DecorativeObject decoration = object(DecorativeObject.class, 3, "Sign", 0);
        GroundObject ground = object(GroundObject.class, 4, "Flowers", 0);
        Tile tile = mock(Tile.class);
        when(tile.getGameObjects()).thenReturn(new GameObject[]{game});
        when(tile.getWallObject()).thenReturn(wall);
        when(tile.getDecorativeObject()).thenReturn(decoration);
        when(tile.getGroundObject()).thenReturn(ground);
        when(scene.getTiles()).thenReturn(new Tile[][][]{{{tile}}});

        for (String key : Arrays.asList("hullObjectNames", "outlineObjectNames", "clickboxObjectNames", "tileObjectNames"))
        {
            configure(key, "1, 2:2\n3:#ff00ff, 4@Lumbridge:#00ff0080");
            assertTrue(plugin.getObjects().isEmpty());
        }
    }

    @Test
    public void namesStillMatchWhileLegacyIdsAndUnnamedObjectsAreIgnored()
    {
        GameObject unnamed = object(GameObject.class, 123, "null", 0);
        GameObject named = object(GameObject.class, 999, "Bank booth", 0);
        GameObject other = object(GameObject.class, 1234, "Tree", 0);
        when(named.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));
        configureClickboxes("123, BANK BOOTH, 1234:#ff00ff # legacy IDs");

        GameObjectSpawned spawned = new GameObjectSpawned();
        for (GameObject object : Arrays.asList(unnamed, named, other))
        {
            spawned.setGameObject(object);
            plugin.onGameObjectSpawned(spawned);
        }

        assertEquals(Collections.singleton(named), plugin.getObjects());
        assertEquals(DEFAULT_FILL_COLOR.getRGB(), render().getRGB(15, 15));
    }

    @Test
    public void onlyTheCurrentTransformedNameMatches()
    {
        GameObject object = object(GameObject.class, 100, "Door", 0);
        ObjectComposition definition = client.getObjectDefinition(100);
        ObjectComposition transformed = mock(ObjectComposition.class);
        when(transformed.getId()).thenReturn(101);
        when(transformed.getName()).thenReturn("Open door");
        when(definition.getImpostor()).thenReturn(transformed);
        when(object.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));

        for (String marker : Arrays.asList("100", "101", "Door"))
        {
            configureClickboxes(marker);
            GameObjectSpawned spawned = new GameObjectSpawned();
            spawned.setGameObject(object);
            plugin.onGameObjectSpawned(spawned);
            assertTrue(plugin.getObjects().isEmpty());
        }

        configureClickboxes("Open door@Lumbridge");
        plugin.getObjects().add(object);
        assertEquals(DEFAULT_FILL_COLOR.getRGB(), render().getRGB(15, 15));
        when(transformed.getName()).thenReturn("Closed door");
        assertEquals(0, render().getRGB(15, 15));
    }

    @Test
    public void invalidTransformsFallBackToNamesButMissingDefinitionsCannotMatch()
    {
        GameObject object = object(GameObject.class, 123, "Bank booth", 0);
        ObjectComposition definition = client.getObjectDefinition(123);
        when(definition.getImpostor()).thenThrow(new IllegalStateException());
        assertEquals(new HashSet<>(Arrays.asList("bank booth@lumbridge", "bank booth")),
                plugin.getObjectSelectors(object));

        when(client.getObjectDefinition(123)).thenReturn(null);
        configureClickboxes("Bank booth, 123");
        GameObjectSpawned spawned = new GameObjectSpawned();
        spawned.setGameObject(object);
        plugin.onGameObjectSpawned(spawned);
        assertTrue(plugin.getObjects().isEmpty());
        assertTrue(plugin.getObjectSelectors(object).isEmpty());
        assertTrue(plugin.getObjectSelectors(null).isEmpty());
    }

    @Test
    public void unsuffixedEntriesUsePresetOneForHullClickboxAndModelOutline()
    {
        GameObject object = object(GameObject.class, 123, "Bank booth", 0);
        when(object.getConvexHull()).thenReturn(new Rectangle(10, 10, 30, 30));
        when(object.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));
        for (String key : Arrays.asList("hullObjectNames", "clickboxObjectNames"))
        {
            configure(key, "Bank booth");
            plugin.getObjects().add(object);
            BufferedImage image = render();
            assertEquals(DEFAULT_FILL_COLOR.getRGB(), image.getRGB(15, 15));
            assertEquals(DEFAULT_BORDER_COLOR.getRGB(), image.getRGB(8, 15));
        }

        configure("outlineObjectNames", "Bank booth");
        plugin.getObjects().add(object);
        render();
        verify(modelOutlineRenderer).drawOutline(object, 2, config.preset1BorderColor(), 0);
    }

    @Test
    public void presetsProvideSeparateFillAndBorderColoursForHullsAndClickboxes()
    {
        GameObject byName = object(GameObject.class, 100, "Bank booth", 0);
        GameObject otherName = object(GameObject.class, 1234, "Tree", 0);
        Rectangle firstShape = new Rectangle(10, 10, 30, 30);
        Rectangle secondShape = new Rectangle(60, 10, 30, 30);
        when(byName.getConvexHull()).thenReturn(firstShape);
        when(byName.getClickbox()).thenReturn(firstShape);
        when(otherName.getConvexHull()).thenReturn(secondShape);
        when(otherName.getClickbox()).thenReturn(secondShape);
        Color redFill = new Color(255, 0, 0, 50);
        Color pinkFill = new Color(255, 0, 255, 50);
        when(config.preset1FillColor()).thenReturn(redFill);
        when(config.preset1BorderColor()).thenReturn(Color.GREEN);
        when(config.preset2FillColor()).thenReturn(pinkFill);
        when(config.preset2BorderColor()).thenReturn(Color.BLUE);

        for (String key : Arrays.asList("hullObjectNames", "clickboxObjectNames"))
        {
            configure(key, "Bank booth:1, Tree:2");
            plugin.getObjects().addAll(Arrays.asList(byName, otherName));
            BufferedImage image = render();

            assertEquals(redFill.getRGB(), image.getRGB(15, 15));
            assertEquals(Color.GREEN.getRGB(), image.getRGB(8, 15));
            assertEquals(pinkFill.getRGB(), image.getRGB(65, 15));
            assertEquals(Color.BLUE.getRGB(), image.getRGB(58, 15));
        }
    }

    @Test
    public void presetOutlinesUseTheirBorderSwatch()
    {
        GameObject object = object(GameObject.class, 123, "Bank booth", 0);
        when(config.preset2BorderColor()).thenReturn(Color.PINK);
        configure("outlineObjectNames", "Bank booth:2");
        plugin.getObjects().add(object);
        render();
        verify(modelOutlineRenderer).drawOutline(object, 2, Color.PINK, 0);
    }

    @Test
    public void inlineColoursRenderWithTheirOwnOpacityForHullsAndClickboxes()
    {
        GameObject object = object(GameObject.class, 123, "Tree", 0);
        when(object.getConvexHull()).thenReturn(new Rectangle(10, 10, 30, 30));
        when(object.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));
        when(config.preset1FillColor()).thenReturn(new Color(1, 2, 3, 17));
        when(config.preset1BorderColor()).thenReturn(new Color(4, 5, 6, 23));
        Map<String, ObjectNameMarkerStyle> cases = Map.of(
                "Tree:#ff00ff", new ObjectNameMarkerStyle(Color.MAGENTA, Color.MAGENTA),
                "Tree:#ff00ff40/#00ff00", new ObjectNameMarkerStyle(new Color(255, 0, 255, 64), Color.GREEN),
                "Tree:#00000000/#0000ff80", new ObjectNameMarkerStyle(new Color(0, 0, 0, 0), new Color(0, 0, 255, 128)));

        for (String key : Arrays.asList("hullObjectNames", "clickboxObjectNames"))
        {
            for (Map.Entry<String, ObjectNameMarkerStyle> entry : cases.entrySet())
            {
                configure(key, entry.getKey());
                plugin.getObjects().add(object);
                BufferedImage image = render();
                assertEquals(entry.getValue().getFillColor().getRGB(), image.getRGB(15, 15));
                assertEquals(entry.getValue().getBorderColor().getRGB(), image.getRGB(8, 15));
            }
        }
    }

    @Test
    public void inlineOutlinesUseTheirBorderColourAndAlpha()
    {
        GameObject object = object(GameObject.class, 123, "Tree", 0);
        configure("outlineObjectNames", "Tree:#ff00ff33/#00ff0080 #Tree");
        plugin.getObjects().add(object);
        render();
        verify(modelOutlineRenderer).drawOutline(object, 2, new Color(0, 255, 0, 128), 0);
    }

    @Test
    public void unavailableAndUnsuffixedEntriesUsePresetOne()
    {
        GameObject object = object(GameObject.class, 123, "Bank booth", 0);
        when(object.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));

        for (String suffix : Arrays.asList("4", "0", "-1", "999999999999999999999"))
        {
            configureClickboxes("Bank booth:" + suffix);
            plugin.getObjects().add(object);
            assertEquals(config.preset1FillColor().getRGB(), render().getRGB(15, 15));
        }

        configureClickboxes("Bank booth");
        plugin.getObjects().add(object);
        assertEquals(DEFAULT_FILL_COLOR.getRGB(), render().getRGB(15, 15));
    }

    @Test
    public void presetThreeDefaultsToBlueAndSwatchChangesApplyImmediately()
    {
        GameObject object = object(GameObject.class, 123, "Bank booth", 0);
        when(object.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));
        configureClickboxes("Bank booth:3");
        plugin.getObjects().add(object);
        assertEquals(new Color(0, 0, 255, 50).getRGB(), render().getRGB(15, 15));

        when(config.preset3FillColor()).thenReturn(Color.ORANGE);
        when(config.preset3BorderColor()).thenReturn(Color.PINK);
        BufferedImage image = render();
        assertEquals(Color.ORANGE.getRGB(), image.getRGB(15, 15));
        assertEquals(Color.PINK.getRGB(), image.getRGB(8, 15));
    }

    @Test
    public void changingMarkingPresetKeepsExistingAssignmentsAndUnsuffixedEntriesOnPresetOne()
    {
        GameObject object = object(GameObject.class, 123, "Bank booth", 0);
        when(object.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));
        when(config.markingPreset()).thenReturn(ObjectNameMarkerPreset.THREE);

        configureClickboxes("Bank booth:2");
        plugin.getObjects().add(object);
        assertEquals(config.preset2FillColor().getRGB(), render().getRGB(15, 15));

        configureClickboxes("Bank booth");
        plugin.getObjects().add(object);
        assertEquals(config.preset1FillColor().getRGB(), render().getRGB(15, 15));
    }

    @Test
    public void tilesUsePresetsOrInlineColoursWithExplicitOpacity()
    {
        WorldView worldView = mock(WorldView.class);
        when(worldView.getId()).thenReturn(WorldView.TOPLEVEL);
        when(worldView.isTopLevel()).thenReturn(true);
        when(worldView.getBaseX()).thenReturn(3190);
        when(worldView.getBaseY()).thenReturn(3190);
        when(worldView.getSizeX()).thenReturn(Constants.SCENE_SIZE);
        when(worldView.getSizeY()).thenReturn(Constants.SCENE_SIZE);
        when(worldView.getScene()).thenReturn(scene);
        when(scene.getExtendedTileSettings()).thenReturn(new byte[4][256][256]);
        when(client.findWorldViewFromWorldPoint(any(WorldPoint.class))).thenReturn(worldView);
        when(client.getTopLevelWorldView()).thenReturn(worldView);
        when(client.getWorldView(WorldView.TOPLEVEL)).thenReturn(worldView);
        when(client.getCameraX()).thenReturn(1344);
        when(client.getCameraY()).thenReturn(1000);
        when(client.getCameraZ()).thenReturn(-200);
        when(client.getCameraPitch()).thenReturn(256);
        when(client.getViewportWidth()).thenReturn(150);
        when(client.getViewportHeight()).thenReturn(150);
        when(client.getScale()).thenReturn(128);
        WallObject object = object(WallObject.class, 123, "Door", 0);
        when(config.preset2FillColor()).thenReturn(new Color(255, 0, 255, 50));
        when(config.preset2BorderColor()).thenReturn(Color.BLUE);
        java.awt.Polygon polygon = Perspective.getCanvasTilePoly(client, LocalPoint.fromWorld(client, PLAYER_LOCATION));
        assertTrue(polygon != null && polygon.getBounds().width > 0 && polygon.getBounds().height > 0);
        Rectangle bounds = polygon.getBounds();
        int centerX = (int) bounds.getCenterX();
        int centerY = (int) bounds.getCenterY();

        Map<String, ObjectNameMarkerStyle> cases = Map.of(
                "Door", new ObjectNameMarkerStyle(DEFAULT_FILL_COLOR, DEFAULT_BORDER_COLOR),
                "Door:2", new ObjectNameMarkerStyle(config.preset2FillColor(), config.preset2BorderColor()),
                "Door:#ff00ff32/#0000ff80", new ObjectNameMarkerStyle(new Color(255, 0, 255, 50), new Color(0, 0, 255, 128)),
                "Door:#00ff00", new ObjectNameMarkerStyle(Color.GREEN, Color.GREEN));
        for (Map.Entry<String, ObjectNameMarkerStyle> entry : cases.entrySet())
        {
            Color fillColor = entry.getValue().getFillColor();
            Color borderColor = entry.getValue().getBorderColor();
            configure("tileObjectNames", entry.getKey());
            plugin.getObjects().add(object);
            BufferedImage image = render();
            assertEquals(fillColor.getRGB(), image.getRGB(centerX, centerY));

            boolean hasBorder = false;
            for (int x = Math.max(0, bounds.x - 2); x < Math.min(image.getWidth(), bounds.x + bounds.width + 3); x++)
            {
                for (int y = Math.max(0, bounds.y - 2); y < Math.min(image.getHeight(), bounds.y + bounds.height + 3); y++)
                {
                    hasBorder |= image.getRGB(x, y) == borderColor.getRGB();
                }
            }
            assertTrue("Tiles must use the selected border swatch", hasBorder);
        }
    }

    @Test
    public void areaFiltersTrackAllObjectTypesWithoutMatchingOtherAreas()
    {
        GameObject game = object(GameObject.class, 1, "Mushroom", 0);
        WallObject wall = object(WallObject.class, 2, "Mushroom", 0);
        DecorativeObject decoration = object(DecorativeObject.class, 3, "Mushroom", 0);
        GroundObject ground = object(GroundObject.class, 4, "Mushroom", 0);
        GameObject outside = object(GameObject.class, 5, "Mushroom", 0);
        for (TileObject object : Arrays.asList(game, wall, decoration, ground))
        {
            when(object.getWorldLocation()).thenReturn(new WorldPoint(3650, 3716, 0));
        }
        Tile tile = mock(Tile.class);
        when(tile.getGameObjects()).thenReturn(new GameObject[]{game, outside});
        when(tile.getWallObject()).thenReturn(wall);
        when(tile.getDecorativeObject()).thenReturn(decoration);
        when(tile.getGroundObject()).thenReturn(ground);
        when(scene.getTiles()).thenReturn(new Tile[][][]{{{tile}}});

        for (String key : Arrays.asList("hullObjectNames", "outlineObjectNames", "clickboxObjectNames", "tileObjectNames"))
        {
            configure(key, "MUSHROOM@FOSSIL ISLAND:2");
            assertEquals(new HashSet<>(Arrays.asList(game, wall, decoration, ground)), plugin.getObjects());
        }
        configureClickboxes("Mushroom@Unknown area:2");
        assertTrue(plugin.getObjects().isEmpty());
    }

    @Test
    public void areaColoursOverrideGlobalColoursRegardlessOfRuleOrder()
    {
        GameObject object = object(GameObject.class, 123, "Bank booth", 0);
        when(object.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));
        for (String markers : Arrays.asList(
                "Bank booth:#0000ff, Bank booth@Lumbridge:#00ff0080, Bank booth@Fossil Island:#ff0000",
                "Bank booth@Fossil Island:#ff0000, Bank booth@Lumbridge:#00ff0080, Bank booth:#0000ff"))
        {
            configureClickboxes(markers);
            plugin.getObjects().add(object);
            assertEquals(new Color(0, 255, 0, 128).getRGB(), render().getRGB(15, 15));
        }
        configureClickboxes("Bank booth@Fossil Island:#ff0000");
        plugin.getObjects().add(object);
        assertEquals(0, render().getRGB(15, 15));
        configureClickboxes("Bank booth@Unknown area:#00ff00, Bank booth:#0000ff");
        plugin.getObjects().add(object);
        assertEquals(Color.BLUE.getRGB(), render().getRGB(15, 15));
    }

    @Test
    public void instanceTemplatesDetermineTheAreaInsteadOfTemporarySceneCoordinates()
    {
        GameObject object = object(GameObject.class, 123, "Bank booth", 0);
        WorldView view = mock(WorldView.class);
        Scene instance = mock(Scene.class);
        when(view.getScene()).thenReturn(instance);
        when(view.getId()).thenReturn(42);
        when(instance.isInstance()).thenReturn(true);
        when(object.getWorldView()).thenReturn(view);
        LocalPoint local = LocalPoint.fromScene(10, 20, view);
        when(object.getLocalLocation()).thenReturn(local);
        when(object.getClickbox()).thenReturn(new Rectangle(10, 10, 30, 30));
        int[][][] chunks = new int[4][13][13];
        for (int[][] plane : chunks)
        {
            for (int[] row : plane)
            {
                Arrays.fill(row, -1);
            }
        }
        when(instance.getInstanceTemplateChunks()).thenReturn(chunks);
        configureClickboxes("Bank booth@Fossil Island:2");

        for (int rotation = 0; rotation < 4; rotation++)
        {
            chunks[0][1][2] = (456 << 14) | (464 << 3) | (rotation << 1) | (2 << 24);
            plugin.getObjects().add(object);
            assertEquals(config.preset2FillColor().getRGB(), render().getRGB(15, 15));
        }
        chunks[0][1][2] = -1;
        assertEquals(0, render().getRGB(15, 15));
        when(instance.getInstanceTemplateChunks()).thenReturn(null);
        assertEquals(0, render().getRGB(15, 15));
        when(instance.getInstanceTemplateChunks()).thenReturn(new int[0][][]);
        assertEquals(0, render().getRGB(15, 15));

        configureClickboxes("Bank booth:2");
        plugin.getObjects().add(object);
        assertEquals(config.preset2FillColor().getRGB(), render().getRGB(15, 15));
    }

    private void configureClickboxes(String names)
    {
        configure("clickboxObjectNames", names);
    }

    private void configure(String key, String markers)
    {
        when(config.hullObjectNames()).thenReturn("hullObjectNames".equals(key) ? markers : "");
        when(config.outlineObjectNames()).thenReturn("outlineObjectNames".equals(key) ? markers : "");
        when(config.clickboxObjectNames()).thenReturn("clickboxObjectNames".equals(key) ? markers : "");
        when(config.tileObjectNames()).thenReturn("tileObjectNames".equals(key) ? markers : "");
        ConfigChanged event = new ConfigChanged();
        event.setGroup("objectnamemarker");
        event.setKey(key);
        plugin.onConfigChanged(event);
    }

    private <T extends TileObject> T object(Class<T> type, int id, String name, int distance)
    {
        T object = mock(type);
        when(object.getId()).thenReturn(id);
        when(object.getWorldLocation()).thenReturn(new WorldPoint(3200 + distance, 3200, 0));
        ObjectComposition definition = mock(ObjectComposition.class);
        when(definition.getId()).thenReturn(id);
        when(definition.getName()).thenReturn(name);
        when(client.getObjectDefinition(id)).thenReturn(definition);
        return object;
    }

    private BufferedImage render()
    {
        BufferedImage image = new BufferedImage(150, 150, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try
        {
            overlay.render(graphics);
        }
        finally
        {
            graphics.dispose();
        }
        return image;
    }
}
