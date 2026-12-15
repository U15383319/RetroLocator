## Retro Structure Compass: Weathered (1.7.10)

A structure compass for **Minecraft 1.7.10**: choose any vanilla or modded structure and the 32-frame animated needle points to the nearest one.

**Requires** [Retro Locator Almanac](../retro-locater) and UniMixins. Install on both client and server.

### Usage

1. Craft with a compass surrounded on four sides by mossy stone bricks:
   ```
     M
   M C M
     M
   ```
2. Right-click to open the translucent structure picker (search by localized name, derived name, mod name, or full id; toggle sort by name/mod; switch prediction mode if allowed by the server).
3. **Visited history & Next structure**: approaching within `history.visitRadius` (64 blocks by default) or teleporting records the structure per player and dimension. **Shift-right-click** (or press **Next**) to advance to the next unvisited instance.
4. **HUD & Map Waypoints**: holding the compass displays the target name, coordinates, distance, and prediction status in a top corner (`client.showHud`, `client.hudSide`, `client.hudLineOffset`). When **JourneyMap 5.x (1.7.10)** is installed, carried compass targets appear as temporary non-persistent waypoints (`client.mapWaypoints`).
5. **Operator Teleport**: players with `/tp` permission (level 2) get a Teleport button that runs `/tp` as the player and places them safely on the surface (or below the Nether ceiling).
