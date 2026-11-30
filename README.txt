ICEsmp 5.7.0 (Paper 1.21.x, Java 21)

BUILD: push this folder to GitHub -> Actions -> Build -> download the ICEsmp artifact (ICEsmp.jar).
INSTALL: drop ICEsmp.jar in /plugins.

OLD VERSIONS / BEDROCK (separate plugins, can't be bundled):
  ViaVersion + ViaBackwards + ViaRewind  (older Java clients)
  Geyser-Spigot + Floodgate              (Bedrock)

/menu = hub with every GUI.
Crates: /crate summon, /crate loot (put ANY item in, incl. /drill, close to save), /crate key, /crate buy (25 gems)
/keyall [amount] + automatic keyall every 30 min.
/spawners = gem spawner shop. Ranks: /rank set <player> <default|media|helper|cowner|owner>  (only op/Owner can give owner + cowner)
Combat tag: 15s after PvP. Logging out = death, teleport/menu commands blocked.
/spawncreate (staff): builds the pagoda spawn north of where you stand (stand on flat ground). /spawn teleports to it. /setspawn sets it manually.
Spawn protection: only op / Owner / Co-Owner can build or break in the spawn area.

CRATES (multiple): /crate  (GUI: left-click preview, right-click buy key)
  Staff: /crate create <name> [gemPrice] | /crate loot <name> | /crate summon <name> | /crate key <name> [player] [amt]
         /crate price <name> <gems> | /crate delete <name> | /crate remove (look at it) | /keyall <crate> [amt]
  Defaults: common, rare, legendary. Every 30 min everyone online gets a key for the first crate (common).

LEADERBOARDS: players use /top (GUI). Staff place holograms at spawn:
  /leaderboard create <kills|deaths|money|gems|playtime>   (placed 2 blocks in front of you)
  /leaderboard remove (stand within 8 blocks) | /leaderboard list      Updates every 30 seconds.
