# Boisson

Agent de trading autonome. Toutes les X minutes il lit l'actualité géopolitique,
macro, corporate et crypto, la donne à Claude avec l'état de ton portefeuille, et
convertit ce qui est exploitable en positions — taille, stop loss et take profit
calculés à partir de ton capital, pas au hasard. Il tourne 24h/24 sur un PC ou un
VPS. Actions US + crypto, via un seul broker.

```
   RSS + Benzinga ──► dédup ──► préfiltre ──► Claude ──► garde-fous risque ──► broker
        (news)        (SQLite)   (mots-clés)  (idées)      (sizing/SL/TP)      (ordres)
                                                                │
                                       positions suivies ◄──────┘
                                       (stops, targets, trailing, timeout)
```

---

## Ce qu'il fait concrètement

À chaque cycle, dans cet ordre — l'ordre compte :

1. **Réconcilie** son livre avec le broker (une position fermée ailleurs est détectée,
   une position non suivie est adoptée avec un stop par défaut).
2. **Protège l'existant** : relit les prix, fait monter les stops (break-even puis
   trailing), et sort si un stop, un target ou la durée max est touché. Ça passe
   *avant* toute nouvelle prise de risque — un cycle qui plante ensuite laisse quand
   même les stops honorés.
3. **Vérifie le kill switch** : perte quotidienne dépassée → liquidation et arrêt
   des entrées jusqu'au lendemain.
4. **Collecte les news**, déduplique contre SQLite, préfiltre le bruit.
5. **Appelle Claude** avec les titres + le portefeuille + ton mandat de risque.
6. **Filtre chaque idée** dans le moteur de risque, calcule la taille, envoie l'ordre.

S'il n'y a aucune news nouvelle, il ne fait pas d'appel au modèle. C'est le cas le
plus fréquent, et c'est ce qui rend le coût supportable.

## Le sizing, précisément

Le modèle propose ; le moteur de risque dispose. Rien ne part chez le broker sans
passer les barrières, et chaque refus est loggé avec sa raison.

La taille sort du **risque**, pas d'un pourcentage arbitraire du capital :

```
risque_€        = book × risk_per_trade_pct × facteur_confiance
quantité        = risque_€ / |entrée − stop|
```

Sur un livre de 1000 € à 1 % de risque et un stop à 10 %, une entrée à 50 € donne
10 € risqués / 5 € par titre = **0,2 titre, soit 10 € de notionnel**. Si le stop est
plus serré, la quantité monte — et c'est là que les plafonds mordent.

Ensuite, dans l'ordre, la quantité est rabotée par :

| Plafond | Défaut | Effet |
|---|---|---|
| Notionnel d'une position | 20 % du book | Un stop serré ne peut pas produire une position énorme |
| Exposition brute totale | 80 % du book | Garde toujours du cash |
| Buying power réel | — | On ne dépense pas ce qu'on n'a pas |
| Notionnel minimum | 10 € | En dessous, on ne passe pas l'ordre |

Le **facteur de confiance** va de 0,5× au seuil minimum à 1,0× à certitude : une idée
à 0,65 de confiance prend la moitié de la taille d'une idée à 1,0. Une confiance
gonflée se traduit donc directement en position surdimensionnée — le prompt le dit
au modèle explicitement.

Autres barrières : une seule position par symbole, cooldown de 90 min avant de
re-rentrer, cap sur le nombre de positions, plancher de prix anti-penny-stock,
allow/deny list, et un ratio récompense/risque forcé à ≥ 1,2 (si le modèle propose
un target qui paie moins que ce qu'il risque, le target est relevé).

## Les stops, précisément

Deux mécaniques, parce que les deux venues ne se comportent pas pareil :

- **Actions, quantité entière** → ordre *bracket* natif chez Alpaca. Le stop et le
  target vivent chez le broker : si l'agent meurt, ils tiennent quand même.
- **Crypto, et actions fractionnées** → Alpaca n'accepte ni bracket ni OCO dessus.
  L'agent gère alors les niveaux lui-même, persistés en SQLite et réévalués à chaque
  cycle. Un redémarrage les retrouve intacts.

Par-dessus : break-even automatique à +3 %, trailing stop optionnel, fermeture
forcée après 72 h, et sortie sur ordre du modèle si la thèse est invalidée.

---

## Installation

```bash
git clone <ce-repo> && cd Boisson
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt

cp .env.example .env   # puis remplis les clés
```

Deux comptes à créer :

- **Anthropic** — https://console.anthropic.com/settings/keys
- **Alpaca** — https://app.alpaca.markets/ (actions US + crypto, compte paper gratuit
  et immédiat). Attention : les clés *paper* et *live* sont différentes.

## Prise en main

```bash
# 1. Sans aucune clé : broker simulé, prix synthétiques. Vérifie que ça tourne.
python -m boisson --mode sim status

# 2. Ce que la couche news récupère là, maintenant.
python -m boisson news

# 3. Analyse complète + sizing, mais AUCUN ordre envoyé. La commande à utiliser
#    pour juger l'agent avant de le lâcher.
python -m boisson --mode paper dryrun

# 4. Un seul cycle, ordres réels sur le compte paper.
python -m boisson --mode paper once

# 5. En continu.
python -m boisson --mode paper run
```

Toutes les commandes :

| Commande | Rôle |
|---|---|
| `run` | Boucle continue |
| `once` | Un cycle puis sortie |
| `dryrun` | Analyse + sizing, zéro ordre |
| `status` | Compte, book, positions ouvertes avec stops et P&L |
| `history` | Derniers trades et décisions (y compris les refus et leur raison) |
| `news` | Ce que la couche news voit maintenant |
| `flat` | Ferme tout, immédiatement |
| `halt` / `resume` | Coupe / rétablit les nouvelles entrées |

`halt` crée un fichier `data/HALT`. Tant qu'il existe : plus aucune entrée, mais les
positions ouvertes restent protégées — les stops continuent de tourner. Couper la
prise de risque n'est pas la même chose qu'abandonner le risque déjà pris.

## Configuration

Tout est dans `config.yaml`, commenté ligne par ligne. Les valeurs qui comptent :

```yaml
allocation: 1000          # le capital que l'agent a le droit de travailler
cycle_seconds: 300        # fréquence d'analyse

risk:
  risk_per_trade_pct: 0.01   # 1 % du book perdu si le trade va au stop
  max_position_pct: 0.20
  max_gross_exposure_pct: 0.80
  max_open_positions: 6
  max_daily_loss_pct: 0.06   # au-delà : liquidation + arrêt jusqu'au lendemain
  min_confidence: 0.62
  allow_short: false
```

`allocation` est un vrai plafond : même si le compte contient 50 000 €, l'agent
dimensionne sur 1000 € + ses gains réalisés. Les profits composent, les pertes
réduisent le book.

Chaque champ est surchargeable par variable d'environnement (`BOISSON_ALLOCATION`,
`BOISSON_RISK_PER_TRADE_PCT`, …) — voir `.env.example`.

### Les sources de news

`news.rss_feeds` accepte **n'importe quelle URL RSS**. C'est le point d'entrée pour
les réseaux sociaux : un pont X→RSS, Telegram→RSS ou une requête Google News
fonctionne tel quel, sans code à écrire.

```yaml
news:
  rss_feeds:
    - https://finance.yahoo.com/news/rssindex
    - https://<ton-pont-rss>/user/<compte-a-suivre>
  keywords: []            # vide = liste de mots-clés marché/géopolitique intégrée
```

En plus des flux, l'agent lit le fil **Benzinga** inclus avec tout compte Alpaca.
C'est la meilleure source du lot : les dépêches arrivent avec les tickers déjà
attachés, ce qui supprime l'essentiel des erreurs d'attribution.

### Le modèle

Par défaut `claude-opus-5` avec `effort: high`. Le prompt système lui demande
explicitement de ne rien renvoyer plutôt que de renvoyer une idée faible — la
plupart des cycles doivent produire zéro idée, et c'est la bonne réponse.

Tu peux ajouter tes propres consignes sans toucher au code :

```yaml
llm:
  extra_instructions: "Pas de biotech. Pas de meme coins. Megacaps liquides uniquement."
```

## Déploiement

**Docker** (recommandé sur VPS) :

```bash
docker compose up -d --build
docker compose logs -f
```

Le volume `boisson-data` contient la base SQLite. Sans lui, un redémarrage perd le
suivi des positions gérées localement — donc les stops crypto. Ne le supprime pas.

**systemd** : `deploy/boisson.service` est prêt, à adapter (`/opt/boisson`).

**Fuseau horaire** : tout est en UTC en interne — la perte quotidienne, les
cooldowns, les timestamps. Le conteneur force `TZ=UTC`.

---

## Coût réel

Le poste de dépense, c'est le modèle, et il n'est pas négligeable face à un livre
de 1000 €. Opus 5 est à 5 $ / 25 $ par million de tokens (entrée / sortie).

Un appel coûte **≈ 0,05 à 0,10 $**. Le prompt système et le schéma d'outil sont mis
en cache (ils sont identiques à chaque cycle), donc l'essentiel de l'entrée est
facturée au tarif cache.

Ce qui compte, c'est le nombre d'appels — et l'agent **n'appelle pas le modèle
quand il n'y a aucune news nouvelle**. En pratique, sur 288 cycles quotidiens à
5 minutes, quelques dizaines déclenchent une analyse. Compte **3 à 8 $/jour**, soit
90 à 240 $/mois. Sur un capital de 1000 €, c'est un coût structurel à regarder en
face avant de lancer.

Les leviers, du plus au moins efficace :

| Levier | Effet |
|---|---|
| `cycle_seconds: 900` | Divise les appels par 3 |
| `llm.model: claude-sonnet-5` | ~40 % moins cher par token |
| `llm.effort: medium` | Moins de tokens de raisonnement par appel |
| `news.keywords: [...]` | Restreint à tes thèmes, coupe le bruit en amont |
| `news.max_items_per_cycle: 20` | Prompt plus court |

## Ce que ça ne fait pas

Autant le dire tout de suite plutôt que de le découvrir en production :

- **Aucun backtest.** Le moteur est piloté par des news en temps réel ; il n'y a pas
  d'historique de dépêches rejouable ici. Le mode `paper` sur plusieurs semaines est
  la seule mesure honnête que tu auras.
- **Latence.** Un flux RSS publie avec des secondes à des minutes de retard, et le
  cycle ajoute jusqu'à `cycle_seconds`. Sur une dépêche vraiment tradée à la
  milliseconde, l'agent arrive après les machines. Il joue la digestion d'une
  nouvelle sur des heures, pas le tick.
- **Slippage et gaps.** Un stop n'est pas une garantie : un gap d'ouverture ou un
  décrochage crypto traverse le niveau. La perte réelle peut dépasser le montant
  risqué calculé.
- **Le short est désactivé** par défaut (`allow_short: false`). Alpaca n'autorise
  pas le short sur crypto de toute façon.
- **Un seul broker.** Alpaca, actions US et crypto. La classe `Broker` est abstraite
  si tu veux en brancher un autre — `boisson/broker/base.py`.

## Tests

```bash
python -m pytest tests/ -q     # 62 tests
```

Ils couvrent le sizing et chaque barrière de risque, les mécaniques de sortie
(stop, target, timeout, break-even, trailing), la dédup et le préfiltre des news,
le parsing RSS, la réconciliation des positions, le kill switch, et un cycle complet
de bout en bout contre un broker simulé.

## Structure

```
boisson/
  config.py      YAML + env, validé par pydantic
  models.py      NewsItem, TradeIdea, ManagedPosition, …
  storage.py     SQLite : dédup, décisions, positions, trades, equity
  risk.py        sizing, plafonds, kill switch, stops/targets/trailing
  engine.py      le cycle
  cli.py         commandes
  news/          RSS, fil Benzinga, agrégateur
  brain/         prompt système, schéma d'outil, appel Claude
  broker/        interface, implémentation Alpaca, simulateur offline
```
