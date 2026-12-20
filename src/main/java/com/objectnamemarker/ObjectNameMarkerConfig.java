package com.objectnamemarker;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup("objectnamemarker")
public interface ObjectNameMarkerConfig extends Config
{
	@ConfigSection(
			name = "Highlights",
			description = "Choose object names to highlight, optionally restricted to a named area.",
			position = 1,
			closedByDefault = false
	)
	String HIGHLIGHTS_SECTION = "highlights";

	@ConfigSection(
			name = "Presets",
			description = "Choose the preset for menu marking and edit the three fill and border colour pairs.",
			position = 0,
			closedByDefault = false
	)
	String PRESETS_SECTION = "presets";

	@ConfigSection(
			name = "Misc",
			description = "Border width, object tile fading, rendering limits and marking menus.",
			position = 2,
			closedByDefault = false
	)
	String MISC_SECTION = "misc";

	@ConfigItem(
			keyName = "hullObjectNames",
			name = "Object hull highlight",
			description = "Highlight object hulls by name.<br>Separate entries with commas or new lines; # starts a comment outside a colour suffix.<br>Optionally append @Area, e.g. Mushroom@Fossil Island:2.<br>Append :1, :2, or :3 for a preset, or :#RRGGBB[AA] for a colour.<br>Separate two hex colours with / for fill/border. AA is optional opacity: 00 transparent, FF opaque; omitted means opaque.",
			position = 3,
			section = HIGHLIGHTS_SECTION
	)
	default String hullObjectNames()
	{
		return "";
	}

	@ConfigItem(
			keyName = "outlineObjectNames",
			name = "Object outline highlight",
			description = "Draw model outlines around objects matching these names.<br>Separate entries with commas or new lines; # starts a comment outside a colour suffix.<br>Optionally append @Area, e.g. Mushroom@Fossil Island:2.<br>Append :1, :2, or :3 for a preset, or :#RRGGBB[AA] for a colour.<br>Separate two hex colours with / for fill/border; outlines use the border. AA is optional opacity: 00 transparent, FF opaque; omitted means opaque.",
			position = 0,
			section = HIGHLIGHTS_SECTION
	)
	default String outlineObjectNames()
	{
		return "";
	}

	@ConfigItem(
			keyName = "clickboxObjectNames",
			name = "Object clickbox highlight",
			description = "Highlight the clickable areas of objects matching these names.<br>Separate entries with commas or new lines; # starts a comment outside a colour suffix.<br>Optionally append @Area, e.g. Mushroom@Fossil Island:2.<br>Append :1, :2, or :3 for a preset, or :#RRGGBB[AA] for a colour.<br>Separate two hex colours with / for fill/border. AA is optional opacity: 00 transparent, FF opaque; omitted means opaque.",
			position = 2,
			section = HIGHLIGHTS_SECTION
	)
	default String clickboxObjectNames()
	{
		return "";
	}

	@ConfigItem(
			keyName = "tileObjectNames",
			name = "Object tile highlight",
			description = "Highlight tiles occupied by objects matching these names.<br>Separate entries with commas or new lines; # starts a comment outside a colour suffix.<br>Optionally append @Area, e.g. Mushroom@Fossil Island:2.<br>Append :1, :2, or :3 for a preset, or :#RRGGBB[AA] for a colour.<br>Separate two hex colours with / for fill/border. AA is optional opacity: 00 transparent, FF opaque; omitted means opaque.",
			position = 1,
			section = HIGHLIGHTS_SECTION
	)
	default String tileObjectNames()
	{
		return "";
	}

	@ConfigItem(
			keyName = "markingPreset",
			name = "Menu marking preset",
			description = "Colour preset used when marking objects from the Shift-right-click menu.",
			position = 0,
			section = PRESETS_SECTION
	)
	default ObjectNameMarkerPreset markingPreset()
	{
		return ObjectNameMarkerPreset.ONE;
	}

	@Alpha
	@ConfigItem(
			keyName = "preset1FillColor",
			name = "Preset 1 fill",
			description = "Fill colour and opacity for preset 1.",
			position = 1,
			section = PRESETS_SECTION
	)
	default Color preset1FillColor()
	{
		return new Color(255, 0, 0, 50);
	}

	@Alpha
	@ConfigItem(
			keyName = "preset1BorderColor",
			name = "Preset 1 border",
			description = "Border and model outline colour and opacity for preset 1.",
			position = 2,
			section = PRESETS_SECTION
	)
	default Color preset1BorderColor()
	{
		return Color.RED;
	}

	@Alpha
	@ConfigItem(
			keyName = "preset2FillColor",
			name = "Preset 2 fill",
			description = "Fill colour and opacity for preset 2.",
			position = 3,
			section = PRESETS_SECTION
	)
	default Color preset2FillColor()
	{
		return new Color(0, 255, 0, 50);
	}

	@Alpha
	@ConfigItem(
			keyName = "preset2BorderColor",
			name = "Preset 2 border",
			description = "Border and model outline colour and opacity for preset 2.",
			position = 4,
			section = PRESETS_SECTION
	)
	default Color preset2BorderColor()
	{
		return Color.GREEN;
	}

	@Alpha
	@ConfigItem(
			keyName = "preset3FillColor",
			name = "Preset 3 fill",
			description = "Fill colour and opacity for preset 3.",
			position = 5,
			section = PRESETS_SECTION
	)
	default Color preset3FillColor()
	{
		return new Color(0, 0, 255, 50);
	}

	@Alpha
	@ConfigItem(
			keyName = "preset3BorderColor",
			name = "Preset 3 border",
			description = "Border and model outline colour and opacity for preset 3.",
			position = 6,
			section = PRESETS_SECTION
	)
	default Color preset3BorderColor()
	{
		return Color.BLUE;
	}

	@Range(min = 1)
	@ConfigItem(
			keyName = "borderThickness",
			name = "Border width",
			description = "Border width in pixels for hull, clickbox and object tile highlights.",
			position = 0,
			section = MISC_SECTION
	)
	default int borderThickness()
	{
		return 1;
	}

	@ConfigItem(
			keyName = "fadeTileOpacity",
			name = "Fade tile opacity",
			description = "When marking tiles occupied by objects, fade the fill from the centre towards the edges.<br>Only affects object tile highlights on objects at least 3x3 tiles in size.",
			position = 1,
			section = MISC_SECTION
	)
	default boolean fadeTileOpacity()
	{
		return false;
	}

	@Range(min = 1, max = 1000)
	@ConfigItem(
			keyName = "maxHighlightedObjects",
			name = "Max highlighted objects",
			description = "Maximum number of matching objects highlighted at once. The nearest objects are shown first.",
			position = 2,
			section = MISC_SECTION
	)
	default int maxHighlightedObjects()
	{
		return 20;
	}

	@Range(min = 1, max = 100)
	@ConfigItem(
			keyName = "renderDistance",
			name = "Render distance",
			description = "Maximum distance in tiles at which matching objects are highlighted.",
			position = 3,
			section = MISC_SECTION
	)
	default int renderDistance()
	{
		return 32;
	}

	@ConfigItem(
			keyName = "shiftRightClickMenuOptions",
			name = "Shift right click menu options",
			description = "Show marking options when Shift-right-clicking an object.<br>Marked objects offer only Unmark object, which removes applicable name rules from all highlight lists.",
			position = 4,
			section = MISC_SECTION
	)
	default boolean shiftRightClickMenuOptions()
	{
		return true;
	}

	@ConfigItem(
			keyName = "includeAreaWhenMarking",
			name = "Include area when marking",
			description = "Append the clicked object's named area to new marks made through the Shift-right-click menu.<br>If no area is recognised, create a global name rule.",
			position = 5,
			section = MISC_SECTION
	)
	default boolean includeAreaWhenMarking()
	{
		return false;
	}
}
