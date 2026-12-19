package com.objectnamemarker;

import com.google.inject.Provides;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
		name = "Object Name Markers",
		description = "Highlight objects by configured object names or IDs",
		tags = {"object", "marker", "highlight", "name", "tile"}
)
public class ObjectNameMarkerPlugin extends Plugin
{
	private static final String CONFIG_GROUP = "objectnamemarker";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ObjectNameMarkerOverlay overlay;

	@Inject
	private ObjectNameMarkerConfig config;

	private final Set<TileObject> objects = new HashSet<>();

	private Set<String> hullObjectNames = new HashSet<>();
	private Set<String> outlineObjectNames = new HashSet<>();
	private Set<String> clickboxObjectNames = new HashSet<>();
	private Set<String> tileObjectNames = new HashSet<>();

	@Provides
	ObjectNameMarkerConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ObjectNameMarkerConfig.class);
	}

	@Override
	protected void startUp()
	{
		rebuildMarkers();
		overlayManager.add(overlay);
		rebuildObjectsOnClientThread();
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
		objects.clear();
		hullObjectNames.clear();
		outlineObjectNames.clear();
		clickboxObjectNames.clear();
		tileObjectNames.clear();
	}

	Set<TileObject> getObjects()
	{
		return objects;
	}

	Set<String> getHullObjectNames()
	{
		return hullObjectNames;
	}

	Set<String> getOutlineObjectNames()
	{
		return outlineObjectNames;
	}

	Set<String> getTileObjectNames()
	{
		return tileObjectNames;
	}

	Set<String> getClickboxObjectNames()
	{
		return clickboxObjectNames;
	}

	Set<String> getObjectIdentifiers(TileObject object)
	{
		Set<String> identifiers = new HashSet<>();

		if (object == null)
		{
			return identifiers;
		}

		identifiers.add(Integer.toString(object.getId()));
		ObjectComposition composition = client.getObjectDefinition(object.getId());

		if (composition == null)
		{
			return identifiers;
		}

		try
		{
			ObjectComposition impostor = composition.getImpostor();

			if (impostor != null)
			{
				composition = impostor;
			}
		}
		catch (RuntimeException ignored)
		{
			// Some objects do not have a valid impostor/transform state.
		}

		identifiers.add(Integer.toString(composition.getId()));
		String name = ObjectNameMarkerParser.normalizeName(composition.getName());

		if (!name.isEmpty() && !"null".equals(name))
		{
			identifiers.add(name);
		}

		return identifiers;
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!CONFIG_GROUP.equals(event.getGroup()))
		{
			return;
		}

		switch (event.getKey())
		{
			case "hullObjectNames":
			case "outlineObjectNames":
			case "clickboxObjectNames":
			case "tileObjectNames":
				rebuildMarkers();
				rebuildObjectsOnClientThread();
				break;
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOADING)
		{
			objects.clear();
		}
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		checkObject(event.getGameObject());
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		objects.remove(event.getGameObject());
	}

	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		checkObject(event.getWallObject());
	}

	@Subscribe
	public void onWallObjectDespawned(WallObjectDespawned event)
	{
		objects.remove(event.getWallObject());
	}

	@Subscribe
	public void onDecorativeObjectSpawned(DecorativeObjectSpawned event)
	{
		checkObject(event.getDecorativeObject());
	}

	@Subscribe
	public void onDecorativeObjectDespawned(DecorativeObjectDespawned event)
	{
		objects.remove(event.getDecorativeObject());
	}

	@Subscribe
	public void onGroundObjectSpawned(GroundObjectSpawned event)
	{
		checkObject(event.getGroundObject());
	}

	@Subscribe
	public void onGroundObjectDespawned(GroundObjectDespawned event)
	{
		objects.remove(event.getGroundObject());
	}

	private void rebuildMarkers()
	{
		hullObjectNames = ObjectNameMarkerParser.parseNames(config.hullObjectNames());
		outlineObjectNames = ObjectNameMarkerParser.parseNames(config.outlineObjectNames());
		clickboxObjectNames = ObjectNameMarkerParser.parseNames(config.clickboxObjectNames());
		tileObjectNames = ObjectNameMarkerParser.parseTileNames(config.tileObjectNames());
	}

	private void rebuildObjectsOnClientThread()
	{
		clientThread.invokeLater(this::rebuildObjects);
	}

	private void rebuildObjects()
	{
		objects.clear();

		if (!hasConfiguredMarkers() || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		Scene scene = client.getScene();
		Tile[][][] tiles = scene.getTiles();

		for (int plane = 0; plane < tiles.length; plane++)
		{
			for (int x = 0; x < tiles[plane].length; x++)
			{
				for (int y = 0; y < tiles[plane][x].length; y++)
				{
					Tile tile = tiles[plane][x][y];

					if (tile == null)
					{
						continue;
					}

					for (GameObject gameObject : tile.getGameObjects())
					{
						checkObject(gameObject);
					}

					checkObject(tile.getWallObject());
					checkObject(tile.getDecorativeObject());
					checkObject(tile.getGroundObject());
				}
			}
		}
	}

	private void checkObject(TileObject object)
	{
		if (object == null || !hasConfiguredMarkers())
		{
			return;
		}

		Set<String> identifiers = getObjectIdentifiers(object);

		if (!Collections.disjoint(hullObjectNames, identifiers)
				|| !Collections.disjoint(outlineObjectNames, identifiers)
				|| !Collections.disjoint(clickboxObjectNames, identifiers)
				|| !Collections.disjoint(tileObjectNames, identifiers))
		{
			objects.add(object);
		}
	}

	private boolean hasConfiguredMarkers()
	{
		return !hullObjectNames.isEmpty()
				|| !outlineObjectNames.isEmpty()
				|| !clickboxObjectNames.isEmpty()
				|| !tileObjectNames.isEmpty();
	}
}
