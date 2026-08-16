# Memento

Every tool, weapon and piece of armour in the world quietly remembers where it has been and who
carried it. Sneak with one in your hand and its history walks out in front of you as a line of
particles, from the spot it was crafted to the ground under your feet.

## What it does

- **Item memory.** Every tool, weapon and piece of armour you are carrying, not just the one in
  your hand, records the route you walk, at 10 Hz and quarter-block precision. Walk a circle round
  a block and the memory is a circle.
- **Where it is stored.** The path is *not* on the item. Every item a player carries walks the same
  route, so the route is written once into a world-side `JourneyStore` (`Journey`, delta-packed to
  4 bytes per point) and each item keeps only the index ranges of it that it was present for
  (`Trail.Span`). Ten tools in a bag cost one path plus ten tiny ranges, so a stack stays a few
  dozen bytes however long its history gets, and inventory sync traffic stays flat.
- **Hover to read it.** The tooltip says how far the item has travelled, how many hands it has
  passed through, and how long ago it was made, no sneaking required to see that it remembers.
- **Sneak to read it.** Hold the item and hold shift. The trail is drawn client-side only, so it
  is visible to whoever is holding the item and to nobody else on the server. Landmarks get their
  own particle: the crafting spot, a death, a buried stash.
- **White is you.** Waypoints you left are white. Every other carrier gets a stable colour derived
  from their UUID, so you can read a shared item's history as distinct hands passing it along.
- **Soul Follower** (`memento:soul_compass`). Crafted from a compass and four echo shards. Its
  needle points at your last death, it stays in your inventory through death, and it records the
  exact block you fell on, so the trail you follow back is your own last walk.
- **Remembrance** (`memento:remembrance`). A rare level-30 enchantment for anything with
  durability. It has no effect handler at all, its only meaning is that the item comes back with
  you when you die, same path the Soul Follower uses.
- **Buried memories.** A shovel or pickaxe found in a chest never belonged to you, a quarter of
  the time it arrives carrying a dead stranger's walk, and that walk ends where they buried
  something. Get within 24 blocks of the end of the trail and the stash is really there.

## Versions

```bash
./gradlew buildAll
```
