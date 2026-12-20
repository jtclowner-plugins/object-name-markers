package com.objectnamemarker;

import com.google.inject.Provides;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.Text;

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

	@Inject
	private ConfigManager configManager;

	private final Set<TileObject> objects = new HashSet<>();

	private Map<String, ObjectNameMarkerRule> hullMarkers = new LinkedHashMap<>();
	private Map<String, ObjectNameMarkerRule> outlineMarkers = new LinkedHashMap<>();
	private Map<String, ObjectNameMarkerRule> clickboxMarkers = new LinkedHashMap<>();
	private Map<String, ObjectNameMarkerRule> tileMarkers = new LinkedHashMap<>();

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
		hullMarkers.clear();
		outlineMarkers.clear();
		clickboxMarkers.clear();
		tileMarkers.clear();
	}

	Set<TileObject> getObjects()
	{
		return objects;
	}

	Map<String, ObjectNameMarkerRule> getHullMarkers()
	{
		return hullMarkers;
	}

	Map<String, ObjectNameMarkerRule> getOutlineMarkers()
	{
		return outlineMarkers;
	}

	Map<String, ObjectNameMarkerRule> getTileMarkers()
	{
		return tileMarkers;
	}

	Map<String, ObjectNameMarkerRule> getClickboxMarkers()
	{
		return clickboxMarkers;
	}

	Set<String> getObjectIdentifiers(TileObject object)
	{
		// IDs precede names so a specific object's rule overrides a shared name's rule.
		Set<String> identifiers = new LinkedHashSet<>();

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
	public void onMenuOpened(MenuOpened event)
	{
		if (!config.shiftRightClickMenuOptions() || !client.isKeyPressed(KeyCode.KC_SHIFT))
		{
			return;
		}

		Set<String> addedObjects = new HashSet<>();
		for (MenuEntry entry : event.getMenuEntries())
		{
			if (entry.getType() != MenuAction.EXAMINE_OBJECT)
			{
				continue;
			}

			String objectKey = entry.getWorldViewId() + ":" + entry.getParam0() + ":" + entry.getParam1() + ":" + entry.getIdentifier();
			if (!addedObjects.add(objectKey))
			{
				continue;
			}

			ObjectComposition definition = client.getObjectDefinition(entry.getIdentifier());
			String name = definition == null ? "" : definition.getName();
			String normalizedName = ObjectNameMarkerParser.normalizeName(name);
			Set<String> identifiers = getMenuIdentifiers(entry, normalizedName);
			if (hasMatchingMarkers(identifiers))
			{
				client.getMenu().createMenuEntry(-1)
						.setOption("Unmark object")
						.setTarget(entry.getTarget())
						.setType(MenuAction.RUNELITE)
						.onClick(selected -> unmarkObject(identifiers));
				continue;
			}
			// Root entries are displayed in reverse insertion order, with name above ID.
			String comment = normalizedName.isEmpty() || "null".equals(normalizedName) ? null : Text.removeTags(name.trim());
			addMarkSubmenu(entry, "Mark object by ID", Integer.toString(entry.getIdentifier()), comment);
			if (!normalizedName.isEmpty() && !"null".equals(normalizedName))
			{
				addMarkSubmenu(entry, "Mark object by Name", name.trim(), null);
			}
		}
	}

	private Set<String> getMenuIdentifiers(MenuEntry entry, String normalizedName)
	{
		String objectId = Integer.toString(entry.getIdentifier());
		Set<String> identifiers = new LinkedHashSet<>();
		identifiers.add(objectId);
		if (!normalizedName.isEmpty() && !"null".equals(normalizedName))
		{
			identifiers.add(normalizedName);
		}

		WorldView worldView = client.getWorldView(entry.getWorldViewId());
		if (worldView == null || worldView.getScene() == null)
		{
			return identifiers;
		}

		Tile[][][] tiles = worldView.getScene().getTiles();
		int plane = worldView.getPlane();
		int x = entry.getParam0();
		int y = entry.getParam1();
		if (tiles == null || plane < 0 || plane >= tiles.length || tiles[plane] == null
				|| x < 0 || x >= tiles[plane].length || tiles[plane][x] == null
				|| y < 0 || y >= tiles[plane][x].length)
		{
			return identifiers;
		}

		Tile tile = tiles[plane][x][y];
		if (tile == null)
		{
			return identifiers;
		}

		List<TileObject> candidates = new ArrayList<>();
		if (tile.getGameObjects() != null)
		{
			Collections.addAll(candidates, tile.getGameObjects());
		}
		candidates.add(tile.getWallObject());
		candidates.add(tile.getDecorativeObject());
		candidates.add(tile.getGroundObject());
		for (TileObject candidate : candidates)
		{
			Set<String> candidateIdentifiers = getObjectIdentifiers(candidate);
			if (candidateIdentifiers.contains(objectId))
			{
				// Examine uses the transformed ID; include the scene object's base ID too.
				identifiers.addAll(candidateIdentifiers);
				break;
			}
		}
		return identifiers;
	}

	private boolean hasMatchingMarkers(Set<String> identifiers)
	{
		return ObjectNameMarkerParser.findRule(ObjectNameMarkerParser.parseMarkers(config.hullObjectNames()), identifiers) != null
				|| ObjectNameMarkerParser.findRule(ObjectNameMarkerParser.parseMarkers(config.outlineObjectNames()), identifiers) != null
				|| ObjectNameMarkerParser.findRule(ObjectNameMarkerParser.parseMarkers(config.clickboxObjectNames()), identifiers) != null
				|| ObjectNameMarkerParser.findRule(ObjectNameMarkerParser.parseMarkers(config.tileObjectNames()), identifiers) != null;
	}

	private void unmarkObject(Set<String> identifiers)
	{
		removeMarkers("hullObjectNames", config::hullObjectNames, identifiers);
		removeMarkers("outlineObjectNames", config::outlineObjectNames, identifiers);
		removeMarkers("clickboxObjectNames", config::clickboxObjectNames, identifiers);
		removeMarkers("tileObjectNames", config::tileObjectNames, identifiers);
	}

	private void removeMarkers(String key, Supplier<String> configuredMarkers, Set<String> identifiers)
	{
		String current = configuredMarkers.get();
		String updated = current;
		for (String identifier : identifiers)
		{
			updated = ObjectNameMarkerParser.removeMarker(updated, identifier);
		}
		if (!updated.equals(current))
		{
			configManager.setConfiguration(CONFIG_GROUP, key, updated);
		}
	}

	private void addMarkSubmenu(MenuEntry source, String option, String identifier, String comment)
	{
		Menu submenu = client.getMenu().createMenuEntry(-1)
				.setOption(option)
				.setTarget(source.getTarget())
				.setType(MenuAction.RUNELITE)
				.setWorldViewId(source.getWorldViewId())
				.setParam0(source.getParam0())
				.setParam1(source.getParam1())
				.setIdentifier(source.getIdentifier())
				.createSubMenu();
		addMarkOption(submenu, "outline", "outlineObjectNames", config::outlineObjectNames, identifier, comment);
		addMarkOption(submenu, "tile", "tileObjectNames", config::tileObjectNames, identifier, comment);
		addMarkOption(submenu, "clickbox", "clickboxObjectNames", config::clickboxObjectNames, identifier, comment);
		addMarkOption(submenu, "hull", "hullObjectNames", config::hullObjectNames, identifier, comment);
	}

	private void addMarkOption(Menu parent, String style, String key, Supplier<String> configuredMarkers, String identifier, String comment)
	{
		ObjectNameMarkerPreset preset = config.markingPreset();
		Color borderColor = ObjectNameMarkerStyle.fromPreset(config, preset.getNumber()).getBorderColor();
		parent.createMenuEntry(0)
				.setOption("Mark " + ColorUtil.wrapWithColorTag(style, borderColor))
				.setTarget("")
				.setType(MenuAction.RUNELITE)
				.onClick(event -> setMarkerPreset(key, configuredMarkers, identifier, config.markingPreset().getNumber(), comment));
	}

	private void setMarkerPreset(String key, Supplier<String> configuredMarkers, String identifier, int preset, String comment)
	{
		String current = configuredMarkers.get();
		String updated = ObjectNameMarkerParser.setMarkerPreset(current, identifier, preset, comment);
		if (!updated.equals(current))
		{
			configManager.setConfiguration(CONFIG_GROUP, key, updated);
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
		hullMarkers = ObjectNameMarkerParser.parseMarkers(config.hullObjectNames());
		outlineMarkers = ObjectNameMarkerParser.parseMarkers(config.outlineObjectNames());
		clickboxMarkers = ObjectNameMarkerParser.parseMarkers(config.clickboxObjectNames());
		tileMarkers = ObjectNameMarkerParser.parseMarkers(config.tileObjectNames());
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

		if (!Collections.disjoint(hullMarkers.keySet(), identifiers)
				|| !Collections.disjoint(outlineMarkers.keySet(), identifiers)
				|| !Collections.disjoint(clickboxMarkers.keySet(), identifiers)
				|| !Collections.disjoint(tileMarkers.keySet(), identifiers))
		{
			objects.add(object);
		}
	}

	private boolean hasConfiguredMarkers()
	{
		return !hullMarkers.isEmpty()
				|| !outlineMarkers.isEmpty()
				|| !clickboxMarkers.isEmpty()
				|| !tileMarkers.isEmpty();
	}
}
