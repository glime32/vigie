<p align="center"><img src="docs/page.png" alt="The Vigie page: 47 of your 148 new players left between 5 and 10 minutes" width="100%"></p>
<p align="center"><sub>Sample data.</sub></p>

New players try your server and leave. Vigie tells you when, and what they were doing just before.

It is a Paper and Folia plugin that serves one web page from your own server. No account, no outside service. *[Version française plus bas.](#français)*

## What the page tells you

- **When you lose them.** One sentence, such as "47 of your 148 new players left between 5 and 10 minutes", and the curve behind it: how many are still there after 1, 5, 10, 30 and 60 minutes, another day, a week later.
- **What happened just before.** They had died, never left the spawn, had stopped moving, or had typed a command that does not exist.
- **The commands they looked for.** If 26 newcomers typed `/rtp` and you do not have it, now you know.
- **Where they were** when they left.
- **When your players are online**, hour by hour over the week, to choose the time of an event.
- **When the server slowed down**, with how many players were on. Not on Folia, where each region has its own clock.

Somebody who arrived less than a day ago is never counted as lost.

## Install

Paper or Folia 26.3, Java 25. Put `vigie-1.0.1.jar` in `plugins/`, restart, and open port 8164. `/vigie` gives you the link.

The key is in the link, after the `#`. Whoever has the link can read the page and nothing else: it changes nothing on the server. `/vigie newkey` makes the old links useless. The page is plain HTTP: put it behind your web server if you want HTTPS.

```yaml
port: 8164
address: ""      # name to put in the link, empty: the one players use to join
keep-days: 90    # older visits are deleted; the page looks at the last 45 days
journal: false   # true writes what the plugin does and why, to send with a bug report
```

Both commands need `vigie.admin`, which operators have.

### If you already use Plan

In the code, not in 1.0.1 yet: with `plan-history: true`, the page also shows the visits [Plan](https://github.com/plan-player-analytics/Plan) recorded before you installed Vigie, so you do not start from an empty page. They are read through Plan's own query API and never copied. Plan does not record what players were doing just before they left, and the page says so.

## What is stored

A SQLite file in `plugins/Vigie/`: for each visit, the player's UUID, start, end, last position, distance from their arrival, time since their last death and since they last moved. For unknown commands, the name only: `/login hunter2` is kept as `login`. No IP address, no chat, no player name.

## Build

`./gradlew build`. The jar is in `build/libs/`.

## Commissions

I write custom plugins for Minecraft servers. Contact: [glime32.github.io/portfolio](https://glime32.github.io/portfolio).

MIT licence. The page uses [Fira Sans](https://github.com/mozilla/Fira), under the SIL Open Font License.

---

## Français

De nouveaux joueurs essaient votre serveur et s'en vont. Vigie vous dit à quel moment, et ce qu'ils faisaient juste avant.

C'est un plugin Paper et Folia qui affiche une page web depuis votre propre serveur. Aucun compte, aucun service extérieur.

La page donne le moment où vous en perdez le plus, en une phrase et une courbe. Puis ce qui s'est passé juste avant : ils venaient de mourir, n'avaient jamais quitté le spawn, ne bougeaient plus, ou avaient tapé une commande qui n'existe pas. Elle liste ces commandes, les endroits où ils sont partis, les heures où vos joueurs sont là et les ralentissements du serveur (sauf sur Folia). Un joueur arrivé depuis moins d'un jour n'est jamais compté comme perdu.

**Installer.** Paper ou Folia 26.3, Java 25. Mettez `vigie-1.0.1.jar` dans `plugins/`, redémarrez, ouvrez le port 8164. `/vigie` donne le lien, `/vigie newkey` rend les anciens inutiles. La page s'affiche en français ou en anglais selon votre navigateur.

**Si vous avez déjà Plan.** Dans le code, pas encore dans la 1.0.1 : avec `plan-history: true`, la page montre aussi les visites que Plan a notées avant l'arrivée de Vigie. Elles sont lues dans Plan, jamais copiées. Plan ne note pas ce que les joueurs faisaient juste avant de partir, et la page le dit.

**Ce qui est gardé.** L'identifiant du joueur, ses heures de visite, sa dernière position, et le nom des commandes inconnues sans ce qui suit. Ni adresse IP, ni message, ni pseudo.

J'écris des plugins sur mesure pour serveurs Minecraft : [glime32.github.io/portfolio](https://glime32.github.io/portfolio).
