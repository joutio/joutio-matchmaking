# AGENTS.md — joutio-matchmaking

Mise en relation des joueurs : **défis**, **appariement public** et **salles**. Un défi nominatif se répond avant le
salon, qui naît à son acceptation. La salle est l'unique point de préparation d'une partie. Package `com.joutio.matchmaking`, base
`joutio_matchmaking`, port local 8090. Service headless.

Lire : `../../AGENTS.md`, [`docs/backend/axon.md`](../../docs/backend/axon.md) (préparation des
commandes, saga non bloquante), [`docs/architecture.md`](../../docs/architecture.md#salles-et-parties),
exposition dans [`docs/api/parties.md`](../../docs/api/parties.md).

## Agrégats

Les trois agrégats sont **éphémères** : un état terminal est gardé 2 min (`*_PURGE`), puis purgé
(`markDeleted()` dans l'`@EventSourcingHandler` du `*PurgedEvent`, ligne de projection supprimée).

Une commande ne porte que l'intention du joueur, **jamais d'instant** : le handler le lit à l'horloge d'Axon
(`GenericEventMessage.clock.instant()`) et le porte dans l'événement ; une deadline d'agrégat le tient de `@Timestamp`.
Les faits qui jugent une commande (plan, compte, profil, blocages, sujet, questions, sièges d'une partie, défis en
attente, salons ouverts) sont lus côté commande par `DuelFactsPort` (voir plus bas), jamais préparés par le BFF.

- **`ChallengeAggregate`** : un défi nominatif, ou une revanche si `sourceGameId` nomme la partie terminée d'origine.
  - Statuts `PENDING|ACCEPTED|ROOM_OPENED|FAILED|DECLINED|CANCELLED|EXPIRED` (`ChallengeStatus`) : `ACCEPTED` attend
    son salon, les cinq derniers sont terminaux.
  - Envoi (`IssueChallengeCommand`, identifiant préparé par l'appelant) jugé par le domaine sur les faits : pas
    soi-même ; adversaire connu (`player:notFound`), ni supprimé (`challenge:opponentDeleted`) ni suspendu à cet
    instant (`challenge:opponentSuspended`, 409) ; sujet publié (`topic:unavailable`) ; aucun blocage dans un sens ou
    dans l'autre (`player:unavailable`, refus générique) ; revanche : partie connue (`game:notFound`), lanceur assis
    (`challenge:rematchNotAllowed`), duel entre humains contre l'autre joueur (`challenge:invalidRematch`) ; aucun
    défi en attente entre eux sur ce sujet, dans aucun sens (`challenge:alreadyPending`, 409) ; quota des défis
    **envoyés** en attente du plan (`challenge:quotaExceeded`, 429). Un refus de plafond porte `limit` (le plan du
    joueur) et `premiumLimit` (`DuelPlan.PREMIUM`).
  - Plafonds du plan, information du domaine (`DuelPlan`) : `FREE` 5 défis / 5 salons partagés / 5 salons bot,
    `PREMIUM` 20 / 20 / 5.
  - Échéance (`ChallengeRules`) : 1 h, 10 s pour une revanche, en **deadline de l'agrégat** (`challenge-expiry`) ;
    l'adversaire accepte (`AcceptChallengeCommand` → `ChallengeAcceptedEvent`, sans salon) ou refuse, idempotents ;
    le lanceur relance toutes les 10 min au plus (`remindableAt`) ou annule
    (`PLAYER_CANCELLED|PLAYER_BLOCKED|ACCOUNT_DELETED`). Accepté, le défi ne connaît son salon qu'une fois ouvert :
    `OpenChallengeRoomCommand(roomId)` → `ChallengeRoomOpenedEvent`, ou `FailChallengeCommand` →
    `ChallengeFailedEvent` ; ces deux commandes viennent de `ChallengeRoomSaga` (ou du balayeur) et sont sans effet sur
    un défi qui n'attend plus son salon. Terminé, il est purgé après 2 min (`challenge-purge`).
- **`MatchmakingAggregate`** : une recherche d'adversaire (`Matchmaking`, `matchmakingId`).
  - Statuts `SEARCHING|COMPLETED|CANCELLED|EXPIRED|FAILED`.
  - `StartMatchmakingCommand(matchmakingId, playerId, topicId)` : sujet publié, puis l'agrégat lit l'Elo (200 sans
    duel classé, `Rating.DEFAULT`), la langue, la couverture du sujet (`TopicLanguageCoverage.of`, sur les questions
    approuvées) et les joueurs en relation de blocage (`ExcludedPlayers`), portés par `MatchmakingStartedEvent`.
  - Ne garde que l'identifiant, le joueur, le statut et la salle.
  - Annulation `PLAYER_CANCELLED` (bouton), `PLAYER_LEFT` (le BFF constate le départ) ou `ACCOUNT_DELETED`.
  - Échec `ROOM_FAILED`, `ROOM_CREATION_TIMEOUT` ou `MATCHMAKING_ERROR` (`MatchmakingFailureReason`).
- **`RoomAggregate`** : deux humains, ou un humain et le bot. Ses joueurs sont des `RoomParticipantEntity` (rôle
  `INITIATOR|INVITEE|GUEST`, présence, dernier appel de l'absent) dans une `List`. Le bot est l'invité d'une salle
  `BOT`, entré dès la création (`RoomEnteredEvent` sans profil) ; il ne compte pas parmi `roomPlayerIds`.
  - Une commande de création par origine (`RoomOrigin`) ; toutes attendent les joueurs 1 j :

    | Commande | Origine | Invité | Jugée |
    |---|---|---|---|
    | `CreateSharedRoomCommand` | `SHARED` | aucun : le premier qui entre par le lien | sujet publié, un salon partagé par sujet (`room:alreadyOpenOnTopic`, 409), quota (`room:quotaExceeded`, 429) |
    | `CreateBotRoomCommand` | `BOT` | compte système, présent d'emblée (`NORMAL` par défaut) | sujet publié, quota des seuls salons bot |
    | `CreateChallengeRoomCommand` | `CHALLENGE`, `REMATCH` (`sourceGameId`) | l'adversaire du défi accepté | non : le défi l'a été |
    | `CreateMatchedRoomCommand` | `MATCHMAKING` | l'apparié | non : la recherche l'a été |

  - Statut d'avancement : `WAITING_PLAYERS → FETCHING_PLAYERS → FETCHING_PLAYED_QUESTIONS → FETCHING_QUESTIONS →
    CREATING_GAME → GAME_CREATED → COMPLETED`, ou `CANCELLED|EXPIRED|FAILED`.
  - **Présence observée** : le BFF émet `EnterRoomCommand(roomId, playerId)` et `LeaveRoomCommand` (`LEFT|OFFLINE`). Il
    compte les sessions STOMP de chaque joueur par salle : la première entre, la dernière sort. Le domaine ne connaît
    aucune session. À l'entrée, l'agrégat exige un sujet publié, refuse le second joueur d'un salon partagé bloqué
    avec son initiateur (`player:unavailable`) et lit l'instantané du joueur (`PlayerSnapshot` : pseudonyme, langue,
    XP du sujet, Elo ; `player:notFound` sans profil), porté par `RoomEnteredEvent`.
  - Avant les deux présences, une sortie n'est pas destructive. Ensuite, elle est sans effet ;
    seule l'annulation par l'initiateur reste possible.
  - **Appel de l'absent** (`RemindRoomCommand`, « wizz ») : un joueur présent appelle l'autre humain, absent, 10 s
    par joueur.
  - **Annulation** (`CancelRoomCommand`) au nom de l'initiateur, avec un motif `PLAYER_CANCELLED|PLAYER_BLOCKED|ACCOUNT_DELETED`.

## Mini-projection côté commande

`DuelFactsProjector` (groupe dédié `matchmaking-command-duel`, rejouable, seul écrivain) tient les tables `cmd_*`, une
ligne par fait par son identifiant ; `DuelFactsPort` (`@AggregatePort`, en paramètre des `@CommandHandler`) les lit et
rend des faits, le domaine juge. Jamais lues par un `@QueryHandler` (règle ArchUnit
`commandSideTablesStayOnTheCommandSide`). Retard de quelques instants accepté.

| Table | Source |
|---|---|
| `cmd_player_plan` | identity : Premium accordé, retiré, échu |
| `cmd_player_account` (supprimé, suspendu jusqu'à) | identity : suspension, réintégration, suppression du compte |
| `cmd_player_profile` (pseudonyme), `cmd_player_language` | player |
| `cmd_block` | player : blocages |
| `cmd_player_rating` (Elo du dernier duel), `cmd_player_topic_xp` (par partie) | progression |
| `cmd_topic` (publié), `cmd_topic_question` (langues, approuvée) | theme |
| `cmd_game_seat` | game : `GameCreatedEvent` (revanches) |
| `cmd_open_challenge` | matchmaking : défis en attente |
| `cmd_open_room` | matchmaking : salons partagés et bot jusqu'à la réunion des joueurs ou leur fin |

Une suppression de compte efface les faits du joueur (profil, langue, plan, Elo, XP, blocages, sièges) et garde la
seule trace de la suppression, pour répondre `opponentDeleted`.

## Sagas

- **`MatchmakingSaga`** : deadline de 10 s (`MatchmakingRules.SEARCH_WINDOW`, `deadlineAt` de l'événement).
  - Le **dernier arrivé** cherche des candidats dans `MatchmakingPoolPort` : même sujet, Elo ±400
    (`MatchmakingRules.RATING_WINDOW`), Elo le plus proche puis plus anciens d'abord.
  - Il filtre localement sur la couverture des langues (union ≥ 7 questions), réserve **la paire**
    (`claimPair` : deux lignes de `matchmaking_claim` insérées dans une transaction à part, rejetée entière si l'une est
    déjà prise) et crée une salle `MATCHMAKING` (fire-and-forget), d'identifiant celui de sa recherche : une création
    rejouée vise la même salle. Il n'en marque les deux recherches
    `MATCHED` qu'à l'accusé `RoomCreatedEvent` (deadline 30 s, échec → `FAILED`), pour que le client
    n'apprenne jamais un `roomId` avant que la salle existe. Une recherche déjà réservée, comme
    initiatrice ou comme candidate, ne peut plus être prise par un tiers.
  - Jamais avec un joueur en relation de blocage : `ExcludedPlayers` (lus côté commande) voyage dans
    `MatchmakingStartedEvent`.
  - Sans adversaire → `EXPIRED`, sans salle : le client décide (relance ou entraînement).
- **`ChallengeRoomSaga`** : relie le défi accepté et son salon, deux agrégats. Elle démarre sur
  `ChallengeAcceptedEvent`, nomme le salon `room-<challengeId>` (un défi ouvre au plus un salon : une création rejouée
  vise le même), s'y associe, envoie `CreateChallengeRoomCommand` et arme `challenge-room-creation` (30 s). À l'accusé
  `RoomCreatedEvent` : `OpenChallengeRoomCommand` ; à l'échéance : `FailChallengeCommand`. Le joueur n'apprend donc
  jamais un salon avant qu'il existe. `ChallengeSweepService` fait échouer un défi resté `ACCEPTED` au-delà du délai et
  de la marge (saga perdue avec sa deadline).
- **`RoomSaga`** : seul créateur de partie. L'expiration suit `expiresAt` de `RoomCreatedEvent`. Les défis sont
  comptés par la projection (`ChallengeMetrics`, `joutio_challenges_total{kind, outcome}` : `kind`
  `CHALLENGE|REMATCH`, `outcome` `SENT|ACCEPTED|DECLINED|CANCELLED|EXPIRED`).
  1. `RoomAllPlayersPresentEvent` : les profils sont déjà portés par les entrées (`PlayerSnapshot`).
  2. Historique des questions jouées : `PlayedQuestionsPort` → game, requête **non bloquante**.
  3. Tirage : `QuestionDrawPort` → theme, non bloquant. Préférence pour les questions jamais
     jouées, difficulté cible tirée de la maîtrise moyenne du sujet
     (`QuestionLevelRules.targetFor` : < 300 EASY, < 1 000 MEDIUM, < 2 500 HARD, sinon EXPERT ; MEDIUM sans
     maîtrise connue).
  4. Le sujet doit être toujours publié (`TopicAvailabilityPort` → theme, `RoomTopicAvailableEvent`), sinon
     `TOPIC_UNAVAILABLE` ou `TOPIC_CHECK_FAILED`.
  5. `CreateGameCommand`, assemblée par `GamePreparationService` (types locaux → contrat de game, bot = compte
     système), en fire-and-forget ; accusé attendu par `GameCreatedEvent` sous 30 s, sinon `GAME_CREATION_TIMEOUT`.

  Chaque callback envoie une commande `Mark*` qui porte le résultat, ou `FailRoomCommand` ; la
  saga ne se modifie jamais depuis un callback. Timeout de chaque étape : 10 s. Noms et durées des deadlines :
  `application/saga/Deadline`.
- **Échecs** (`RoomFailureReason`) : `PLAYED_QUESTIONS_FAILED|TIMEOUT`,
  `QUESTION_DRAW_FAILED|TIMEOUT`, `TOPIC_CHECK_FAILED`, `TOPIC_NOT_AVAILABLE_IN_LANGUAGE`,
  `GAME_CREATION_TIMEOUT`, `ROOM_PREPARATION_FAILED`, `ROOM_PREPARATION_STALLED` (balayeur). Ils
  passent tous par `RoomFailureRecorder` (log WARN `Échec de salle` et
  `joutio_room_failures_total{reason}`). Le motif est poussé au client (`ROOM_FAILED`).
- **Balayeurs** (tâches récurrentes db-scheduler, 1 min, une exécution dans le cluster ;
  `SweepTaskConfiguration`) : ils rattrapent les deadlines en mémoire perdues avec leur pod.
  - `ChallengeSweepService` : défi `PENDING` dont l'échéance est passée depuis 10 min → expiré ; défi résolu non
    purgé → purge.
  - `RoomSweepService` : salle `WAITING_PLAYERS` dont l'échéance est passée depuis 10 min →
    expirée ; salle en préparation depuis plus de 1 min → `ROOM_PREPARATION_STALLED` ; salle terminale non
    purgée → purge.
  - `MatchmakingSweepService` : recherche `SEARCHING` 30 s après son échéance → expirée ; recherche
    terminale non purgée → purge.
- `OfflinePlayerRoomHandler` : sur `PlayerWentOfflineEvent` (player), fait sortir le joueur
  (`OFFLINE`) des salles en attente où il est présent.
- `AccountDeletionHandler` : sur `UserAccountDeletedEvent` (identity), annule ses défis en attente, envoyés ou reçus
  (au nom du lanceur), ses salles non terminées (au nom de leur initiateur) et ses recherches en cours, motif
  `ACCOUNT_DELETED`. L'event store n'est pas effacé : défis, salles et recherches sont éphémères et purgés.
- `PlayerBlockRoomHandler` : sur `PlayerBlockedEvent` (player), annule les défis en attente et les salles
  `WAITING_PLAYERS` entre les deux joueurs, au nom de leur lanceur ou initiateur (`PLAYER_BLOCKED`).

## Lectures fournies

Standard de l'[avenant du 2026-12-03](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-03--le-record-du-domaine-et-ses-événements) :
les lectures renvoient les records du domaine `Challenge`, `Room` et `Matchmaking`, tels que `ChallengeProjection`,
`RoomProjection` et `MatchmakingProjection` les tiennent. Chaque événement s'y applique (`Challenge.apply`,
`Room.apply`, `Matchmaking.apply`, `version` =
séquence), puis la projection pousse le record entier aux abonnés de la ressource, au commit. La purge supprime la
ligne sans rien pousser : l'état terminal reste affiché. Aucun `*Response`, aucune lecture de l'event store, aucun groupe local. Toute écriture d'une
salle ou d'une recherche passe par sa projection, sinon ses abonnés restent sur l'ancienne valeur.

| Requête | Usage |
|---|---|
| `SearchChallengesQuery(SearchRequest)` | `SearchResponse<Challenge>` (recherche du SDK) : filtres `challengerId`, `opponentId`, `status`, `sourceGameId` (revanche : `NOT_BLANK`), `createdAt` ; les plus récents d'abord sans tri demandé |
| `WatchChallengesQuery(playerId)` | **veille** du fil du BFF : aucune valeur initiale (`null`), puis chaque `Challenge` changé dont le joueur est l'une des parties |
| `GetRoomQuery(roomId)` | **requête d'abonnement** (écran et canal du salon du BFF) : la salle, `null` tant que la projection ne l'a pas écrite ou après sa purge, puis la salle à chaque changement |
| `GetRoomsByPlayerQuery(playerId)` | `List<Room>` des salles non terminales du joueur ; lue par les écrans du BFF (coque, Défis) |
| `WatchRoomsQuery(playerId)` | **veille** du fil du BFF : aucune valeur initiale (`null`), puis chaque `Room` changée dont le joueur est participant |
| `GetMatchmakingQuery(matchmakingId)` | **requête d'abonnement** (écran et canal de la recherche du BFF) : la recherche, `null` tant qu'elle n'est pas écrite, puis la recherche à chaque changement |

La salle porte ses participants (`RoomParticipant` : rôle, présence, prochain appel de l'absent) et le motif d'un
échec (`failureReason`) : le client n'a rien à replier en dehors du record.

Persistance, une ligne par fait lu (`V4`) : `challenge_entry` (défi), `room_entry` (salle), `room_participant` (un
joueur dans une salle : table des salles d'un joueur), `matchmaking_entry` (recherche et pool), `matchmaking_claim` ;
plus les tables `cmd_*` côté commande. Méthodes dérivées seulement
(`DerivedQueriesTest`) et recherche du SDK pour les défis (`ChallengePersistenceTest` sur Postgres), sauf la réservation `insertIfAbsent` (`insert … on conflict do nothing` natif) ; les filtres entre deux joueurs et le tri du pool se font en mémoire.

## Contrats (`joutio-matchmaking-domain`)

- Requêtes : `ChallengeQuery` (`GetChallengeQuery`, `SearchChallengesQuery`, `WatchChallengesQuery`), `RoomQuery`
  (`GetRoomQuery`, `GetRoomsByPlayerQuery`, `WatchRoomsQuery`), `MatchmakingQuery` (`GetMatchmakingQuery`).
- Records servis (`@QueryModel`) : `Challenge`, `Room` (`RoomParticipant`), `Matchmaking` ; événements scellés
  `ChallengeEvent`, `RoomEvent`, `MatchmakingEvent` (`DomainEvent`).
- [ADR 0004](../../docs/backend/decisions/0004-modelisation-ddd.md) : identifiants typés (`RoomIdentifier`,
  `MatchmakingIdentifier`, `PlayerIdentifier`, `TopicIdentifier`, `GameIdentifier`, `QuestionIdentifier`), value
  objects (`PlayerSnapshot`, `QuestionSnapshot`, `DrawnQuestions`, `PlayedQuestions`, `ExcludedPlayers`, `Rating`,
  `TopicXp`…), faits jugés (`DuelPlan`, `DuelAccount`, `RematchSource`, `PendingChallenges`, `OpenRooms`,
  `BlockRelations`, `PlayableTopic`), motifs en enums (`ChallengeCancelReason`, `RoomFailureReason`,
  `RoomCancelReason`, `MatchmakingCancelReason`, `MatchmakingFailureReason`), problèmes `ChallengeProblems`,
  `DuelProblems`, `RoomProblems`, `MatchmakingProblems`, `MatchmakingValueProblems`.
- Événements utiles hors du service :
  - `ChallengeIssued/Accepted/Declined/Reminded/Cancelled/Expired/PurgedEvent` (notification, BFF), chacun avec les
    deux joueurs ;
  - `RoomCreated/Reminded/Cancelled/Expired/PurgedEvent` (notification, BFF) ;
  - `RoomCompletedEvent` (notification ; progression : badge Défis, par `origin.fromChallenge()` et `initiatorId`) ;
  - `RoomEnteredEvent` et `RoomLeftEvent`, avec `roomPlayerIds`. `RoomCancelled`, `RoomExpired` et `RoomCompleted`
    portent aussi `roomPlayerIds`, que plus aucun consommateur ne lit depuis `live-salles-matchmaking`.
- Contrats consommés : `joutio-game-domain`, `joutio-theme-domain`, `joutio-player-domain`,
  `joutio-identity-domain`, `joutio-progression-domain` (Elo et XP du sujet, côté commande).

## Commandes

```bash
mvn -q -pl joutio-matchmaking-domain test
mvn -pl joutio-matchmaking-infrastructure test
```

## Pièges

- Ports sortants à **types locaux** (`DrawnQuestions`, `PlayedQuestions`), jamais un type d'un autre
  `*-domain`, et toujours en `CompletableFuture`. Leurs adaptateurs (`infrastructure/out/query`) font la traduction.
- Deux répliques : `room-saga`, `matchmaking-saga`, `room-projection` et `matchmaking-projection`
  sont segmentés (`application.yml`, [axon](../../docs/backend/axon.md#segments-et-répliques)).
  Aucun `@Scheduled` : un balayeur est une tâche récurrente db-scheduler.
- Le pool est lu dans `matchmaking-projection`, un autre processor que la saga : la saga relit le pool toutes les 500 ms
  (deadline `matchmaking-retry`) tant que sa recherche court, pour ne pas manquer la recherche plus ancienne dont la
  projection serait en retard. Dès qu'une autre recherche a réservé cette recherche comme candidate (`isClaimed`), elle arrête
  ses reprises et attend son `RoomCreatedEvent` ; les réservations passent par un `insert … on conflict do nothing`
  (aucune exception ni log ERROR en cas de course). Métriques : `joutio_matchmaking_wait_seconds`,
  `joutio_matchmaking_outcomes_total`.
