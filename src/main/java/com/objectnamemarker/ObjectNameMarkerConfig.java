package com.objectnamemarker;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup("objectnamemarker")
public interface ObjectNameMarkerConfig extends Config
{
	@ConfigItem(
			keyName = "hullObjectNames",
			name = "Object hull highlight",
			description = "Object names or IDs to render as filled convex hulls. Mix names and IDs separated by commas or new lines; supports # comments.",
			position = 0
	)
	default String hullObjectNames()
	{
		return "";
	}

	@ConfigItem(
			keyName = "outlineObjectNames",
			name = "Object outline highlight",
			description = "Object names or IDs to render with model outlines. Mix names and IDs separated by commas or new lines; supports # comments.",
			position = 1
	)
	default String outlineObjectNames()
	{
		return "";
	}

	@ConfigItem(
			keyName = "clickboxObjectNames",
			name = "Object clickbox highlight",
			description = "Object names or IDs to highlight their clickable areas. Mix names and IDs separated by commas or new lines; supports # comments.",
			position = 2
	)
	default String clickboxObjectNames()
	{
		return "";
	}

	@ConfigItem(
			keyName = "tileObjectNames",
			name = "Object tile highlight",
			description = "Object names or IDs to render tile highlights for. Mix names and IDs separated by commas or new lines; supports # comments.",
			position = 3
	)
	default String tileObjectNames()
	{
		return "";
	}

	@Alpha
	@ConfigItem(
			keyName = "hullColor",
			name = "Hull colour",
			description = "Fill colour for object hull highlights.",
			position = 4
	)
	default Color hullColor()
	{
		return new Color(0, 255, 0, 50);
	}

	@Alpha
	@ConfigItem(
			keyName = "outlineColor",
			name = "Outline colour",
			description = "Colour for object outline highlights.",
			position = 5
	)
	default Color outlineColor()
	{
		return new Color(0, 255, 0);
	}

	@Alpha
	@ConfigItem(
			keyName = "clickboxColor",
			name = "Clickbox colour",
			description = "Fill and border colour for object clickbox highlights.",
			position = 6
	)
	default Color clickboxColor()
	{
		return new Color(0, 255, 0, 50);
	}

	@Alpha
	@ConfigItem(
			keyName = "tileFillColor",
			name = "Tile fill colour",
			description = "Fill colour for highlighted tiles.",
			position = 7
	)
	default Color tileFillColor()
	{
		return new Color(0, 255, 0, 50);
	}

	@Alpha
	@ConfigItem(
			keyName = "tileBorderColor",
			name = "Tile border colour",
			description = "Border colour for highlighted tiles.",
			position = 8
	)
	default Color tileBorderColor()
	{
		return new Color(0, 255, 0, 0);
	}

	@Range(min = 1)
	@ConfigItem(
			keyName = "borderThickness",
			name = "Border width",
			description = "Width of hull, clickbox, and tile highlight borders.",
			position = 9
	)
	default int borderThickness()
	{
		return 1;
	}

	@ConfigItem(
			keyName = "fadeTileOpacity",
			name = "Fade tile opacity",
			description = "Fade tile fill opacity from the centre/core outward.",
			position = 10
	)
	default boolean fadeTileOpacity()
	{
		return false;
	}

	@Range(min = 1, max = 1000)
	@ConfigItem(
			keyName = "maxHighlightedObjects",
			name = "Max highlighted objects",
			description = "Safety limit for the number of matching objects rendered at once.",
			position = 11
	)
	default int maxHighlightedObjects()
	{
		return 20;
	}

	@Range(min = 1, max = 100)
	@ConfigItem(
			keyName = "renderDistance",
			name = "Render distance",
			description = "Only render matching objects within this many tiles.",
			position = 12
	)
	default int renderDistance()
	{
		return 32;
	}
}
