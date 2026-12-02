# MLSAC 2.1.7 an AI anticheat for Minecraft servers

**MLSAC** is a machine-learning anticheat. The plugin watches how players fight — aim, clicks, movement
around the target — and sends compact feature windows to the MLSAC cloud, where neural networks score
them for KillAura, TriggerBot, AimAssist and Reach. What happens to a cheater (alerts, damage
reduction, kicks, bans) is configured in presets on [mlsac.net](https://mlsac.net).

**FLARE** is a separate model for Crystal PvP: crystal aura, anchor aura, auto surround and auto web.
It comes to every paid plan on November 10, 2026, with plugin 2.1.1.
[What it catches and how it was tested](https://mlsac.net/news/flare-crystal-pvp).

🇷🇺 [Русский ниже](#mlsac-20--ии-античит-для-серверов-minecraft)

## Download

Get the ready plugin from **[mlsac.net](https://mlsac.net/wiki/start/install)**:

| Server Java | Jar |
|---|---|
| Java 21 or newer | `MLSAC-2.0.x-java21.jar` |
| Java 17 | `MLSAC-2.0.x-java17.jar` |

## Requirements

- Paper and forks (Purpur, Pufferfish, Leaf…), Spigot, Folia
- Minecraft 1.16.5 – 26.x
- Java 17+
- A licence key from mlsac.net (there is a free plan)

PacketEvents is bundled — nothing else to install. WorldGuard is optional (regions without checks).

## Install

1. Stop the server; remove an old MLSAC 1.x jar if there is one.
2. Put the jar into `plugins/` and start the server.
3. Paste your licence key into `plugins/MLSAC/config.yml` → `api-key`, then `/mlsac reload`.
4. Set up models, punishments and menus in **Configs** on mlsac.net.

Full guide: [mlsac.net/wiki](https://mlsac.net/wiki/start/install).

## Networks (BungeeCord, Velocity)

Each server keeps a player's buffer, violation level and check history (the AVG on the nametag) in memory, so
moving to another server used to start them from zero. The FLARE buffer is carried the same way. To carry them across the network, give every server the same `server-identity.family`, point
them at one Redis and turn on `server-identity.shared-buffer` in `plugins/MLSAC/config.yml`:

```yaml
server-identity:
  family: "my-network"
  shared-buffer:
    enabled: true
    keep-minutes: 15
    redis:
      host: "10.0.0.5"
      port: 6379
      password: "…"
```

A player's buffer is read from Redis when they join and written back as it changes (every half second at most)
and when they leave. Redis work runs on its own thread; while Redis is down, buffers stay local and sync again
once it is back.

## Building from source

```bash
./gradlew build
```

Jars land in `build/dist/`. Modules: `core` (backend link, config, packets), `pipeline` (feature
extraction and windows), `features` (alerts, menus, nametags, punishments), `suppression` (suppression
ladder), `app` (bootstrap).

> The public source does not contain the protected transport used by the official build for the Ultra
> model. A build from this repository talks to the backend over the plain protocol; Ultra on the
> newest protocol needs the official jar from mlsac.net.

## Licence

Source-available — see [LICENSE](LICENSE). You may read, build and run it on your own servers, and
change it for personal use as long as the telemetry the plugin sends by default stays intact; you may
not redistribute it, sell it or use it to build other anticheats or cheats. Third-party components:
[THIRD-PARTY-NOTICES](THIRD-PARTY-NOTICES).

---

# MLSAC 2.1.7 это ИИ-античит для серверов Minecraft

**MLSAC** — античит на машинном обучении. Плагин смотрит, как игрок дерётся: прицел, клики, движение
вокруг цели, — и отправляет компактные окна признаков в облако MLSAC. Там нейросети оценивают их на
KillAura, TriggerBot, AimAssist и Reach. Что делать с читером (алерты, снижение урона, кики, баны),
настраивается в пресетах на [mlsac.net](https://mlsac.net).

**FLARE** — отдельная модель для Crystal PvP: кристалл-аура, якорь-аура, авто-сурраунд и авто-паутина.
С 10 ноября 2026 года она будет на всех платных тарифах, вместе с плагином 2.1.1.
[Что она ловит и как мы её проверяли](https://mlsac.net/news/flare-crystal-pvp).

## Скачать

Готовый плагин — на **[mlsac.net](https://mlsac.net/wiki/start/install)**:

| Java сервера | Jar |
|---|---|
| Java 21 и новее | `MLSAC-2.0.x-java21.jar` |
| Java 17 | `MLSAC-2.0.x-java17.jar` |

## Требования

- Paper и форки (Purpur, Pufferfish, Leaf…), Spigot, Folia
- Minecraft 1.16.5 – 26.x
- Java 17+
- Ключ лицензии с mlsac.net (есть бесплатный тариф)

PacketEvents уже внутри — больше ничего ставить не нужно. WorldGuard по желанию (регионы без проверки).

## Установка

1. Останови сервер; если стоял MLSAC 1.x, удали старый jar.
2. Положи jar в `plugins/` и запусти сервер.
3. Вставь ключ лицензии в `plugins/MLSAC/config.yml` → `api-key`, затем `/mlsac reload`.
4. Модели, наказания и меню настраиваются во вкладке **«Конфиги»** на mlsac.net.

Подробно: [mlsac.net/wiki](https://mlsac.net/wiki/start/install).

## Сети (BungeeCord, Velocity)

Каждый сервер хранит буфер, уровень нарушений и историю проверок игрока (AVG на нике) у себя в памяти, поэтому
при переходе на другой сервер они начинались с нуля. Буфер FLARE переносится так же. Чтобы они переходили вместе с игроком, задай всем серверам один `server-identity.family`,
подключи их к одному Redis и включи `server-identity.shared-buffer` в `plugins/MLSAC/config.yml`:

```yaml
server-identity:
  family: "my-network"
  shared-buffer:
    enabled: true
    keep-minutes: 15
    redis:
      host: "10.0.0.5"
      port: 6379
      password: "…"
```

Буфер игрока читается из Redis при входе и записывается обратно при изменении (не чаще раза в полсекунды) и при
выходе. Работа с Redis идёт в отдельном потоке; пока Redis недоступен, буферы остаются локальными и снова
синхронизируются, когда он вернётся.

## Сборка из исходников

```bash
./gradlew build
```

Jar появятся в `build/dist/`.

> В открытых исходниках нет защищённого транспорта, которым официальная сборка общается с моделью
> Ultra. Сборка из этого репозитория работает по обычному протоколу; Ultra на новейшем протоколе —
> только с официальным jar с mlsac.net.

## Лицензия

Код открыт для чтения — см. [LICENSE](LICENSE). Можно читать, собирать и запускать на своих серверах,
а также изменять для личного использования, если телеметрия, которую плагин передаёт по умолчанию,
остаётся без изменений; нельзя распространять, продавать и использовать для создания других
античитов или читов.
