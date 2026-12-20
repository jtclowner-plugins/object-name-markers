# Object Name Markers
Object Name Marker allows objects to be highlighted by name, with optional area filters, without first marking them in-game.

## Features
- Highlight objects using configurable object names
- Object hull, outline, and clickbox highlights
- Tile highlights for tiles occupied by objects
- Three fill/border colour presets with a remembered menu marking choice
- Inline hex colours with optional opacity and separate fill/border values
- Shift-right-click marking menus for object names

All four highlight lists accept names separated by commas or new lines, with `#` comments. For example: `Bank booth, Tree`. Names and area names are case insensitive. Numeric object IDs are not supported.

Optionally append `@Area`, e.g. `Mushroom@Fossil Island:2`, to restrict a rule to a [named area](docs/areas.md). **Include area when marking** (off by default under **Misc**) adds this automatically through the Shift-right-click menu; if no area is recognised, it creates a global name rule. Area-specific rules take priority over global rules.

Settings are grouped into **Presets**, **Highlights** and **Misc**. **Presets** appears first and contains the three fill/border pairs. Presets start as red, green and blue, with translucent fills and opaque borders; model outlines use the border colour.

Use the **Menu marking preset** dropdown at the top of **Presets** to choose the preset for new marks. The choice is remembered, with preset 1 selected by default.

Append `:1`, `:2`, or `:3` to any name to use that preset for the corresponding highlight type:

```text
Bank booth:1
Mushroom:2
Tree:3
Door
```

Here, `Door` uses preset 1. An unavailable numeric suffix, such as `:4`, also uses preset 1. Numeric suffixes select colours rather than changing tile size. For repeated entries with the same name and area, the last entry wins.

You can also append a hex colour directly to a name. A single colour sets both fill and border; a pair separated by `/` sets **fill first, border second**. Model outlines use the border colour.

```text
Mushroom:#ff00ff             # opaque magenta fill and border
Tree:#ff00ff80               # magenta fill and border at roughly 50% opacity
Door:#ff00ff40/#00ff00        # translucent magenta fill, opaque green border
Bank booth:#00000000/#ffffff80 # transparent fill, white border at roughly 50% opacity
```

Use **#RRGGBB** for fully opaque colours, or **#RRGGBBAA** to set opacity explicitly. The final `AA` byte ranges from `00` (transparent) to `FF` (opaque). Six-digit colours are always opaque and do not inherit a preset's opacity. Each half of a fill/border pair can use either format. Presets and direct colours can be mixed in the same list, and trailing `#` comments still work after a colour suffix.

Use **Object clickbox highlight** to highlight the clickable areas of matching objects. **Border width** applies to hull, clickbox, and tile borders, including presets.

Under **Misc**, **Fade tile opacity** fades the fill from the centre towards the edges when marking tiles occupied by objects at least 3x3 tiles in size. It only affects **Object tile highlight**.

**Shift right click menu options**, enabled by default under **Misc**, adds **Mark object by Name** when Shift-right-clicking an unmarked object. It shows the object's name in the usual menu colour and opens one submenu in this order: **Mark outline**, **Mark tile**, **Mark clickbox**, **Mark hull**. Only the highlight name is coloured using the selected preset's border colour. Each action records that preset number in the corresponding highlight list. Other entries, preset assignments and comments are preserved.

Marked objects offer only a direct **Unmark object** action. It removes applicable name rules from all four highlight lists while preserving rules restricted to other areas.

_Note: Unlike other object markers plugins, which marks specific object instances at specific locations, Object Name Markers highlights all game, wall, decorative, and ground objects that match the configured list_
