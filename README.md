# Tracker Sync

A RuneLite plugin that sends your own timers to your tracker page, so the page can show
when your herb run, trees and bird houses are ready without RuneLite being open.

This first version sends:

- **Farming patches**: every patch RuneLite's Time Tracking plugin has seen, with its crop, its state and when it will be done.
- **Bird houses**: the four Fossil Island spaces, and when each seeded house will be full.
- **Farming contract**: the current contract and how its Farming Guild patch is doing.
- **Emotes and music** (its own switch): which emotes and music tracks you have unlocked, as your emote tab and
  music tab show them when you open them. The tracker keeps these for its owner only.

## What it does and does not do

Tracker Sync is read-only in the game.

- It reads what the built-in **Time Tracking** plugin has already saved for your character,
  your RuneLite account hash, and your own character's name. Time Tracking needs to be switched on.
- With **Send emotes and music** on, it also reads your own emote tab while it is open, and each track your own
  music tab lists (through the music tab's own script callback, the same one RuneLite's Music plugin uses). It only reads them.
- It never sends input to the game, adds menu entries, draws overlays or changes any interface.
- It reads nothing about other players, chat, your position or your world.
- It sends to one fixed address, the tracker's, over HTTPS. It cannot be pointed anywhere else.
- It sends nothing until you paste a link code **and** switch on **Send timers** or **Send emotes and music**. All are off to begin with.
- It does not send from seasonal, Deadman or beta worlds.

It sends when something changes, at most once a minute, and checks in every fifteen minutes otherwise.

## Setting it up

1. On the tracker page, open **Account**, then **RuneLite link**, and press **Link RuneLite**. Copy the code. It is shown once.
2. In RuneLite, open **Tracker Sync** in the plugin list and paste the code into **Link code**.
3. Tick **Send timers**. RuneLite shows a warning that the plugin talks to a server its developers do not run; accept it.
4. Log in. Within a minute the tracker's **Timers** card shows what Time Tracking knows.

The first post ties the code to that character. A code used from another character is refused.
**Unlink** on the tracker page stops a code working at once; make a new one to link again.

## What is sent

One JSON post with your account hash, your character's name as a label, and a list of timers.
Each timer has a kind, an id, a group, a label such as `Falador: Ranarr`, a state, the time it
will be ready and the time it was last seen. Nothing else.

## Development

`./gradlew run` starts RuneLite in developer mode with the plugin loaded. To log in there, follow
RuneLite's [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) page.

`./gradlew build` compiles the plugin and runs its tests.

RuneLite keeps the classes that describe farming patches and bird houses private to its Time Tracking
plugin, so the ones needed to read its saved states are copied here unchanged apart from the package
line. They are the files in `farming` and `hunter` that carry RuneLite's own copyright notice. Do not
edit them by hand. After a RuneLite update that adds patches or crops, refresh them with:

```
scripts/update-runelite.sh /path/to/a/runelite/checkout
```

`scripts/runelite-commit.txt` records the RuneLite commit they were last copied from.

## Licence

BSD 2-Clause, the same as RuneLite. See `LICENSE`.
