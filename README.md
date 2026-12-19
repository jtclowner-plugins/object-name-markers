# Object Name Markers
Object Name Marker allows objects to be highlighted by name or ID, without first marking them in-game.

## Features
- Highlight objects using configurable object names or IDs
- Object hull, outline, and clickbox highlights
- Tile highlights for tiles occupied by objects

All four highlight lists accept names and numeric object IDs together, separated by commas or new lines, with `#` comments. For example: `Bank booth, 12345`. Names are case insensitive. IDs can match the base object or its current transformed variant, including objects without a name.

Use **Object clickbox highlight** to highlight the clickable areas of matching objects. **Clickbox colour** controls the fill and border colour, including opacity; **Border width** controls the border thickness.

_Note: Unlike other object markers plugins, which marks specific object instances at specific locations, Object Name Markers highlights all game, wall, decorative, and ground objects that match the configured list_
