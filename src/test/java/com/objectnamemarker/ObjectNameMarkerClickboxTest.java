package com.objectnamemarker;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Collections;
import net.runelite.api.Client;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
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

public class ObjectNameMarkerClickboxTest
{
    private static final WorldPoint PLAYER_LOCATION = new WorldPoint(3200, 3200, 0);
    private static final Color CLICKBOX_COLOR = new Color(40, 80, 120, 128);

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
    private Scene scene;

    @Before
    public void setUp() throws Exception
    {
        mocks = MockitoAnnotations.openMocks(this);

        Constructor<ObjectNameMarkerOverlay> constructor = ObjectNameMarkerOverlay.class.getDeclaredConstructor(
                Client.class, ObjectNameMarkerPlugin.class, ObjectNameMarkerConfig.class, ModelOutlineRenderer.class);
        constructor.setAccessible(true);
        overlay = constructor.newInstance(client, plugin, config, mock(ModelOutlineRenderer.class));

        Player player = mock(Player.class);
        when(player.getWorldLocation()).thenReturn(PLAYER_LOCATION);
        when(client.getLocalPlayer()).thenReturn(player);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        scene = mock(Scene.class);
        when(client.getScene()).thenReturn(scene);
        when(scene.getTiles()).thenReturn(new Tile[0][][]);
        when(config.clickboxColor()).thenReturn(CLICKBOX_COLOR);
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
        assertTrue(plugin.getClickboxObjectNames().isEmpty());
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
        assertTrue(plugin.getClickboxObjectNames().isEmpty());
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

            assertEquals(CLICKBOX_COLOR.getRGB(), image.getRGB(15, 15));
            assertEquals("Clickbox holes must stay clear", 0, image.getRGB(25, 25));
            assertEquals("Configured border extends outside the shape", CLICKBOX_COLOR.getRGB(), image.getRGB(8, 15));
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

        plugin.getClickboxObjectNames().clear();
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
        assertEquals(CLICKBOX_COLOR.getRGB(), render().getRGB(15, 15));
        verify(nearest).getClickbox();
        verify(farther, never()).getClickbox();
    }

    private void configureClickboxes(String names)
    {
        when(config.clickboxObjectNames()).thenReturn(names);
        ConfigChanged event = new ConfigChanged();
        event.setGroup("objectnamemarker");
        event.setKey("clickboxObjectNames");
        plugin.onConfigChanged(event);
    }

    private <T extends TileObject> T object(Class<T> type, int id, String name, int distance)
    {
        T object = mock(type);
        when(object.getId()).thenReturn(id);
        when(object.getWorldLocation()).thenReturn(new WorldPoint(3200 + distance, 3200, 0));
        ObjectComposition definition = mock(ObjectComposition.class);
        when(definition.getName()).thenReturn(name);
        when(client.getObjectDefinition(id)).thenReturn(definition);
        return object;
    }

    private BufferedImage render()
    {
        BufferedImage image = new BufferedImage(50, 50, BufferedImage.TYPE_INT_ARGB);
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
