# Object Name Markers
Object Name Marker allows objects to be highlighted by name or ID, without first marking them in-game.

## Features
- Highlight objects using configurable object names or IDs
- Object hull, outline, and clickbox highlights
- Tile highlights for tiles occupied by objects
- Three fill/border colour presets with a remembered menu marking choice
- Inline hex colours with optional opacity and separate fill/border values
- Shift-right-click marking menus for object names and IDs

All four highlight lists accept names and numeric object IDs together, separated by commas or new lines, with `#` comments. For example: `Bank booth, 12345`. Names are case insensitive. IDs can match the base object or its current transformed variant, including objects without a name.

Settings are grouped into **Presets**, **Highlights** and **Misc**. **Presets** appears first and contains the three fill/border pairs. Presets start as red, green and blue, with translucent fills and opaque borders; model outlines use the border colour.

Use the **Menu marking preset** dropdown at the top of **Presets** to choose the preset for new marks. The choice is remembered, with preset 1 selected by default.

Append `:1`, `:2`, or `:3` to any name or ID to use that preset for the corresponding highlight type:

```text
Bank booth:1
1234:2 #Tree
Tree:3
Door
```

Here, `Door` uses preset 1. An unavailable numeric suffix, such as `:4`, also uses preset 1. Numeric suffixes select colours rather than changing tile size. If both a name and an ID match an object, the ID's style wins; for repeated entries with the same name or ID, the last entry wins.

You can also append a hex colour directly to a name or ID. A single colour sets both fill and border; a pair separated by `/` sets **fill first, border second**. Model outlines use the border colour.

```text
1234:#ff00ff                 # opaque magenta fill and border
Tree:#ff00ff80               # magenta fill and border at roughly 50% opacity
Door:#ff00ff40/#00ff00        # translucent magenta fill, opaque green border
Bank booth:#00000000/#ffffff80 # transparent fill, white border at roughly 50% opacity
```

Use **#RRGGBB** for fully opaque colours, or **#RRGGBBAA** to set opacity explicitly. The final `AA` byte ranges from `00` (transparent) to `FF` (opaque). Six-digit colours are always opaque and do not inherit a preset's opacity. Each half of a fill/border pair can use either format. Presets and direct colours can be mixed in the same list, and trailing `#` comments still work after a colour suffix.

Use **Object clickbox highlight** to highlight the clickable areas of matching objects. **Border width** applies to hull, clickbox, and tile borders, including presets.

Under **Misc**, **Fade tile opacity** fades the fill from the centre towards the edges when marking tiles occupied by objects at least 3x3 tiles in size. It only affects **Object tile highlight**.

**Shift right click menu options**, enabled by default under **Misc**, adds **Mark object by Name** and **Mark object by ID** when Shift-right-clicking an unmarked object. Both show the object's name in the usual menu colour. Each opens one submenu in this order: **Mark outline**, **Mark tile**, **Mark clickbox**, **Mark hull**. Only the highlight name is coloured using the selected preset's border colour. Each action records that preset number in the corresponding highlight list; ID marks also include the object's name as a comment, such as `1234:3 #Tree`. Other entries, preset assignments and comments are preserved.

Marked objects offer only a direct **Unmark object** action. It removes the matching name and ID rules from all four highlight lists, including base IDs when examining a transformed object.

_Note: Unlike other object markers plugins, which marks specific object instances at specific locations, Object Name Markers highlights all game, wall, decorative, and ground objects that match the configured list_
