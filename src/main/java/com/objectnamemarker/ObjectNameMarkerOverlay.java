package com.objectnamemarker;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.awt.Stroke;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.GroundObject;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;
import java.util.Comparator;

class ObjectNameMarkerOverlay extends Overlay
{
    private static final int OUTLINE_WIDTH = 2;
    private static final int OUTLINE_FEATHER = 0;

    private final Client client;
    private final ObjectNameMarkerPlugin plugin;
    private final ObjectNameMarkerConfig config;
    private final ModelOutlineRenderer modelOutlineRenderer;

    @Inject
    private ObjectNameMarkerOverlay(
            Client client,
            ObjectNameMarkerPlugin plugin,
            ObjectNameMarkerConfig config,
            ModelOutlineRenderer modelOutlineRenderer
    )
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        this.modelOutlineRenderer = modelOutlineRenderer;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
        setPriority(PRIORITY_LOW);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        Player localPlayer = client.getLocalPlayer();

        if (localPlayer == null)
        {
            return null;
        }

        WorldPoint playerLocation = localPlayer.getWorldLocation();
        Stroke stroke = new BasicStroke(config.borderThickness());
        List<TileObject> objects = new ArrayList<>(plugin.getObjects());
        objects.sort(Comparator.comparingInt(object -> object.getWorldLocation().distanceTo(playerLocation)));
        int rendered = 0;

        for (TileObject object : objects)
        {
            if (rendered >= config.maxHighlightedObjects())
            {
                break;
            }

            if (object.getWorldLocation().distanceTo(playerLocation) > config.renderDistance())
            {
                continue;
            }

            Set<String> identifiers = plugin.getObjectIdentifiers(object);
            boolean renderedSomething = false;

            Integer preset = ObjectNameMarkerParser.findPreset(plugin.getHullMarkers(), identifiers);
            if (preset != null)
            {
                renderHull(graphics, object, stroke, getStyle(preset));
                renderedSomething = true;
            }

            preset = ObjectNameMarkerParser.findPreset(plugin.getOutlineMarkers(), identifiers);
            if (preset != null)
            {
                renderModelOutline(object, getStyle(preset).getBorderColor());
                renderedSomething = true;
            }

            preset = ObjectNameMarkerParser.findPreset(plugin.getTileMarkers(), identifiers);
            if (preset != null)
            {
                renderTiles(graphics, object, stroke, getStyle(preset));
                renderedSomething = true;
            }

            preset = ObjectNameMarkerParser.findPreset(plugin.getClickboxMarkers(), identifiers);
            if (preset != null)
            {
                renderClickbox(graphics, object, stroke, getStyle(preset));
                renderedSomething = true;
            }

            if (renderedSomething)
            {
                rendered++;
            }
        }

        return null;
    }

    private ObjectNameMarkerStyle getStyle(int preset)
    {
        return ObjectNameMarkerStyle.fromPreset(config, preset);
    }

    private void renderModelOutline(TileObject object, Color outlineColor)
    {
        if (object instanceof GameObject)
        {
            modelOutlineRenderer.drawOutline((GameObject) object, OUTLINE_WIDTH, outlineColor, OUTLINE_FEATHER);
            return;
        }

        if (object instanceof WallObject)
        {
            modelOutlineRenderer.drawOutline((WallObject) object, OUTLINE_WIDTH, outlineColor, OUTLINE_FEATHER);
            return;
        }

        if (object instanceof DecorativeObject)
        {
            modelOutlineRenderer.drawOutline((DecorativeObject) object, OUTLINE_WIDTH, outlineColor, OUTLINE_FEATHER);
            return;
        }

        if (object instanceof GroundObject)
        {
            modelOutlineRenderer.drawOutline((GroundObject) object, OUTLINE_WIDTH, outlineColor, OUTLINE_FEATHER);
        }
    }

    private void renderClickbox(Graphics2D graphics, TileObject object, Stroke stroke, ObjectNameMarkerStyle style)
    {
        Shape clickbox = object.getClickbox();

        if (clickbox == null)
        {
            return;
        }

        OverlayUtil.renderPolygon(graphics, clickbox, style.getBorderColor(), style.getFillColor(), stroke);
    }

    private void renderHull(Graphics2D graphics, TileObject object, Stroke stroke, ObjectNameMarkerStyle style)
    {
        Shape hull = getConvexHull(object);

        if (hull == null)
        {
            return;
        }

        OverlayUtil.renderPolygon(graphics, hull, style.getBorderColor(), style.getFillColor(), stroke);
    }

    private Shape getConvexHull(TileObject object)
    {
        if (object instanceof GameObject)
        {
            return ((GameObject) object).getConvexHull();
        }

        if (object instanceof WallObject)
        {
            return ((WallObject) object).getConvexHull();
        }

        if (object instanceof DecorativeObject)
        {
            return ((DecorativeObject) object).getConvexHull();
        }

        if (object instanceof GroundObject)
        {
            return ((GroundObject) object).getConvexHull();
        }

        return null;
    }

    private void renderTiles(Graphics2D graphics, TileObject object, Stroke stroke, ObjectNameMarkerStyle style)
    {
        if (object instanceof GameObject)
        {
            renderGameObjectTiles(graphics, (GameObject) object, stroke, style);
            return;
        }

        renderSingleTileObjectTiles(graphics, object, stroke, style);
    }

    private void renderGameObjectTiles(Graphics2D graphics, GameObject object, Stroke stroke, ObjectNameMarkerStyle style)
    {
        WorldPoint base = WorldPoint.fromScene(
                client,
                object.getSceneMinLocation().getX(),
                object.getSceneMinLocation().getY(),
                object.getPlane()
        );

        int objectMinX = base.getX();
        int objectMinY = base.getY();
        int objectMaxX = base.getX() + object.sizeX() - 1;
        int objectMaxY = base.getY() + object.sizeY() - 1;

        renderTileArea(
                graphics,
                objectMinX,
                objectMinY,
                objectMaxX,
                objectMaxY,
                object.sizeX(),
                object.sizeY(),
                object.getPlane(),
                stroke,
                style
        );
    }

    private void renderSingleTileObjectTiles(Graphics2D graphics, TileObject object, Stroke stroke, ObjectNameMarkerStyle style)
    {
        WorldPoint base = object.getWorldLocation();

        renderTileArea(
                graphics,
                base.getX(),
                base.getY(),
                base.getX(),
                base.getY(),
                1,
                1,
                base.getPlane(),
                stroke,
                style
        );
    }

    private void renderTileArea(
            Graphics2D graphics,
            int minX,
            int minY,
            int maxX,
            int maxY,
            int objectWidth,
            int objectHeight,
            int plane,
            Stroke stroke,
            ObjectNameMarkerStyle style
    )
    {
        CoreRect core = getCoreRect(minX, minY, maxX, maxY);
        boolean canFade = objectWidth >= 3 && objectHeight >= 3;
        int maxDistance = getMaxDistanceFromCore(minX, minY, maxX, maxY, core);

        for (int x = minX; x <= maxX; x++)
        {
            for (int y = minY; y <= maxY; y++)
            {
                LocalPoint localPoint = LocalPoint.fromWorld(client, new WorldPoint(x, y, plane));

                if (localPoint == null)
                {
                    continue;
                }

                Polygon tilePoly = Perspective.getCanvasTilePoly(client, localPoint);

                if (tilePoly == null)
                {
                    continue;
                }

                int distanceFromCore = distanceFromRect(x, y, core.minX, core.minY, core.maxX, core.maxY);
                Color fillColor;
                if (canFade)
                {
                    fillColor = getTileFillColor(style.getFillColor(), distanceFromCore, maxDistance);
                }
                else
                {
                    fillColor = style.getFillColor();
                }

                OverlayUtil.renderPolygon(
                        graphics,
                        tilePoly,
                        style.getBorderColor(),
                        fillColor,
                        stroke
                );
            }
        }
    }

    private Color getTileFillColor(Color base, int distanceFromCore, int maxDistance)
    {
        if (!config.fadeTileOpacity() || maxDistance <= 0 || distanceFromCore <= 0)
        {
            return base;
        }

        int effectiveMaxDistance = Math.max(maxDistance, 3);

        double t = Math.min(1.0, distanceFromCore / (double) effectiveMaxDistance);
        double alphaMultiplier = 1.0 - (0.5 * t);
        int alpha = (int) Math.round(base.getAlpha() * alphaMultiplier);

        return new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);
    }

    private int getMaxDistanceFromCore(int minX, int minY, int maxX, int maxY, CoreRect core)
    {
        int maxDistance = distanceFromRect(minX, minY, core.minX, core.minY, core.maxX, core.maxY);
        maxDistance = Math.max(maxDistance, distanceFromRect(maxX, minY, core.minX, core.minY, core.maxX, core.maxY));
        maxDistance = Math.max(maxDistance, distanceFromRect(minX, maxY, core.minX, core.minY, core.maxX, core.maxY));
        maxDistance = Math.max(maxDistance, distanceFromRect(maxX, maxY, core.minX, core.minY, core.maxX, core.maxY));
        return maxDistance;
    }

    private CoreRect getCoreRect(int minX, int minY, int maxX, int maxY)
    {
        return new CoreRect(
                (minX + maxX) / 2,
                (minY + maxY) / 2,
                (minX + maxX + 1) / 2,
                (minY + maxY + 1) / 2
        );
    }

    private int distanceFromRect(int x, int y, int minX, int minY, int maxX, int maxY)
    {
        int dx = 0;

        if (x < minX)
        {
            dx = minX - x;
        }
        else if (x > maxX)
        {
            dx = x - maxX;
        }

        int dy = 0;

        if (y < minY)
        {
            dy = minY - y;
        }
        else if (y > maxY)
        {
            dy = y - maxY;
        }

        return Math.max(dx, dy);
    }

    private static class CoreRect
    {
        private final int minX;
        private final int minY;
        private final int maxX;
        private final int maxY;

        private CoreRect(int minX, int minY, int maxX, int maxY)
        {
            this.minX = minX;
            this.minY = minY;
            this.maxX = maxX;
            this.maxY = maxY;
        }
    }
}
