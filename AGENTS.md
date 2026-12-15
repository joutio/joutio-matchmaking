# AGENTS.md — joutio-matchmaking

Mise en relation des joueurs : **appariement public** et **salles**. Un défi nominatif est une étape de la
salle (`INVITED`). La salle est l'unique point de préparation d'une partie. Package `com.joutio.matchmaking`, base
`joutio_matchmaking`, port local 8090. Service headless.

Lire : `../../AGENTS.md`, [`docs/backend/axon.md`](../../docs/backend/axon.md) (préparation des
commandes, saga non bloquante), [`docs/architecture.md`](../../docs/architecture.md#salles-et-parties),
exposition dans [`docs/api/parties.md`](../../docs/api/parties.md).

## Agrégats

Les deux agrégats sont **éphémères** : un état terminal est gardé 2 min (`*_PURGE`), puis purgé
(`markDeleted()` dans l'`@EventSourcingHandler` du `*PurgedEvent`, ligne de projection supprimée).

- **`MatchmakingAggregate`** : un ticket par recherche.
  - Statuts `SEARCHING|COMPLETED|CANCELLED|EXPIRED|FAILED`.
  - Ne garde que l'identifiant, le joueur, le statut et la salle. Les critères et la
    `TopicLanguageCoverage` (préparée par le BFF) voyagent dans `MatchmakingStartedEvent`.
  - Annulation `PLAYER_CANCELLED` (bouton), `PLAYER_LEFT` (le BFF constate le départ) ou `ACCOUNT_DELETED`.
  - Échec `ROOM_FAILED`, `ROOM_CREATION_TIMEOUT` ou `MATCHMAKING_ERROR` (`MatchmakingFailureReason`).
- **`RoomAggregate`** : deux humains, ou un humain et le bot. Ses joueurs sont des `RoomParticipantEntity` (rôle
  `INITIATOR|INVITEE|GUEST`, présence, dernier appel de l'absent) dans une `List`. Le bot est l'invité d'une salle
  `BOT`, entré dès la création (`RoomEnteredEvent` sans profil) ; il ne compte pas parmi `roomPlayerIds`.
  - L'origine (`RoomOrigin`), fixée à la création par le BFF ou la saga d'appariement, décide du second joueur :

    | Origine | Invité | Statut initial | Échéance |
    |---|---|---|---|
    | `CHALLENGE`, `REMATCH` (`sourceGameId`) | joueur nommé, qui accepte ou refuse | `INVITED` | 1 h, 10 s pour une revanche, puis 1 j une fois acceptée |
    | `SHARED` | aucun : le premier qui entre par le lien | `WAITING_PLAYERS` | 1 j |
    | `MATCHMAKING` | nommé, consentement donné par la recherche | `WAITING_PLAYERS` | 1 j |
    | `BOT` | compte système, présent d'emblée | `WAITING_PLAYERS` | 1 j |

    L'agrégat refuse un invité incohérent avec l'origine et un défi contre soi-même.
  - Statut d'avancement : `INVITED → WAITING_PLAYERS → FETCHING_PLAYERS → FETCHING_PLAYED_QUESTIONS →
    FETCHING_QUESTIONS → CREATING_GAME → GAME_CREATED → COMPLETED`, ou
    `DECLINED|CANCELLED|EXPIRED|FAILED`.
  - **Invitation** : `AcceptRoomInvitationCommand` et `DeclineRoomInvitationCommand`, invité seul, idempotentes.
    Personne n'entre en `INVITED` (`RoomInvitationPendingProblem`). L'échéance de l'étape (`expiresAt`) est dans
    l'agrégat : une expiration plus précoce (deadline de l'invitation arrivée après l'acceptation) est ignorée.
  - **Présence observée** : le BFF émet `EnterRoomCommand` (avec le `PlayerSnapshot` qu'il a préparé) et
    `LeaveRoomCommand` (`LEFT|OFFLINE`). Il compte les sessions STOMP de chaque joueur par salle : la première entre, la
    dernière sort. Le domaine ne connaît aucune session.
  - Avant les deux présences, une sortie n'est pas destructive. Ensuite, elle est sans effet ;
    seule l'annulation par l'initiateur reste possible.
  - **Relance** (`RemindRoomCommand`, `RoomRules`), selon l'étape (`RoomRemindedEvent.stage`) :
    - `INVITATION` : le lanceur renvoie son défi, toutes les 10 min au plus depuis l'envoi puis la relance
      précédente ; `remindableAt` dans le read model ;
    - `PRESENCE` (« wizz ») : un joueur présent appelle l'autre humain, absent, 10 s par joueur.
  - **Annulation** (`CancelRoomCommand`) au nom de l'initiateur, avec un motif `PLAYER_CANCELLED|PLAYER_BLOCKED|ACCOUNT_DELETED`.
  - Chaque commande porte son instant (`createdAt`, `enteredAt`…) : l'agrégat ne lit jamais l'horloge. Sagas,
    balayeurs et gestionnaires le tirent de l'événement déclencheur ou de la `Clock` (`ClockConfiguration`).

## Sagas

- **`MatchmakingSaga`** : deadline de 10 s (`MatchmakingRules.SEARCH_WINDOW`, `deadlineAt` de l'événement).
  - Le **dernier arrivé** cherche des candidats dans `MatchmakingPoolPort` : même sujet, Elo ±400
    (`MatchmakingRules.RATING_WINDOW`), Elo le plus proche puis plus anciens d'abord.
  - Il filtre localement sur la couverture des langues (union ≥ 7 questions), réserve **la paire**
    (`claimPair` : deux lignes de `matchmaking_claim` insérées dans une transaction à part, rejetée entière si l'une est
    déjà prise) et crée une salle `MATCHMAKING` (fire-and-forget), d'identifiant celui de sa recherche : une création
    rejouée vise la même salle. Il n'en marque les deux tickets
    `MATCHED` qu'à l'accusé `RoomCreatedEvent` (deadline 30 s, échec → `FAILED`), pour que le client
    n'apprenne jamais un `roomId` avant que la salle existe. Une recherche déjà réservée, comme
    initiatrice ou comme candidate, ne peut plus être prise par un tiers.
  - Jamais avec un joueur en relation de blocage : le BFF passe `ExcludedPlayers` (blocages de player, dans les deux
    sens) dans `StartMatchmakingCommand`.
  - Sans adversaire → `EXPIRED`, sans salle : le client décide (relance ou entraînement).
- **`RoomSaga`** : seul créateur de partie. L'expiration suit `expiresAt` de `RoomCreatedEvent`, puis celle de
  `RoomAcceptedEvent`. Elle compte les défis par issue (`RoomInvitationRecorder`,
  `joutio_room_invitations_total{origin, outcome}` : `SENT|ACCEPTED|DECLINED|CANCELLED|EXPIRED`).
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
  - `RoomSweepService` : salle `INVITED` ou `WAITING_PLAYERS` dont l'échéance est passée depuis 10 min →
    expirée ; salle en préparation depuis plus de 1 min → `ROOM_PREPARATION_STALLED` ; salle terminale non
    purgée → purge.
  - `MatchmakingSweepService` : recherche `SEARCHING` 30 s après son échéance → expirée ; ticket
    terminal non purgé → purge.
- `OfflinePlayerRoomHandler` : sur `PlayerWentOfflineEvent` (player), fait sortir le joueur
  (`OFFLINE`) des salles en attente où il est présent.
- `AccountDeletionHandler` : sur `UserAccountDeletedEvent` (identity), annule ses salles non terminées (au nom de
  leur initiateur) et ses recherches en cours, motif `ACCOUNT_DELETED`. L'event store n'est pas effacé : salles et
  recherches sont éphémères et purgées.
- `PlayerBlockRoomHandler` : sur `PlayerBlockedEvent` (player), annule les salles `INVITED` ou `WAITING_PLAYERS` entre
  les deux joueurs (invité ou participant), au nom de leur initiateur (`PLAYER_BLOCKED`).

## Lectures fournies

Standard de l'[avenant du 2026-12-03](../../docs/backend/decisions/0002-vues-servies-bff-passerelle.md#avenant-du-2026-12-03--le-record-du-domaine-et-ses-événements) :
les lectures renvoient les records du domaine `Room` et `Matchmaking`, tels que `RoomProjection` et
`MatchmakingProjection` les tiennent. Chaque événement s'y applique (`Room.apply`, `Matchmaking.apply`, `version` =
séquence), puis la projection pousse le record entier aux abonnés de la ressource, au commit. La purge supprime la
ligne sans rien pousser : l'état terminal reste affiché. Aucun `*Response`, aucune lecture de l'event store, aucun groupe local. Toute écriture d'une
salle ou d'un ticket passe par sa projection, sinon ses abonnés restent sur l'ancienne valeur.

| Requête | Usage |
|---|---|
| `GetRoomQuery(roomId)` | **requête vivante** (`room` au catalogue du BFF) : la salle, `null` tant que la projection ne l'a pas écrite ou après sa purge, puis la salle à chaque changement |
| `GetRoomsByPlayerQuery(playerId)` | `List<Room>` des salles non terminales du joueur, invitations comprises ; lue une fois (`GET /api/queries/my-rooms`, gardes de création du BFF) |
| `GetMatchmakingQuery(matchmakingId)` | **requête vivante** (`matchmaking`) : le ticket, `null` tant qu'il n'est pas écrit, puis le ticket à chaque changement |

La salle porte ses participants (`RoomParticipant` : rôle, présence, prochain appel de l'absent) et le motif d'un
échec (`failureReason`) : le client n'a rien à replier en dehors du record.

Persistance, une ligne par fait lu (`V3`) : `room_entry` (salle), `room_participant` (un joueur dans une salle : table
des salles d'un joueur), `matchmaking_entry` (recherche et pool), `matchmaking_claim`. Méthodes dérivées seulement
(`DerivedQueriesTest`), sauf la réservation `insertIfAbsent` (`insert … on conflict do nothing` natif) ; les filtres entre deux joueurs et le tri du pool se font en mémoire.

## Contrats (`joutio-matchmaking-domain`)

- Requêtes : `RoomQuery` (`GetRoomQuery`, `GetRoomsByPlayerQuery`), `MatchmakingQuery` (`GetMatchmakingQuery`).
- Records servis (`@QueryModel`) : `Room` (`RoomParticipant`), `Matchmaking` ; événements scellés `RoomEvent`,
  `MatchmakingEvent` (`DomainEvent`).
- [ADR 0004](../../docs/backend/decisions/0004-modelisation-ddd.md) : identifiants typés (`RoomIdentifier`,
  `MatchmakingIdentifier`, `PlayerIdentifier`, `TopicIdentifier`, `GameIdentifier`, `QuestionIdentifier`), value
  objects (`PlayerSnapshot`, `QuestionSnapshot`, `DrawnQuestions`, `PlayedQuestions`, `ExcludedPlayers`, `Rating`,
  `TopicXp`…), motifs en enums (`RoomFailureReason`, `RoomCancelReason`, `MatchmakingCancelReason`,
  `MatchmakingFailureReason`), problèmes `RoomProblems`, `MatchmakingProblems`, `MatchmakingValueProblems`.
- Événements utiles hors du service :
  - `RoomCreated/Accepted/Declined/Reminded/Cancelled/Expired/PurgedEvent` (notification, BFF) ;
  - `RoomCompletedEvent` (notification ; progression : badge Défis, par `origin` et `initiatorId`) ;
  - `RoomEnteredEvent` et `RoomLeftEvent`, avec `roomPlayerIds`. `RoomCancelled`, `RoomExpired` et `RoomCompleted`
    portent aussi `roomPlayerIds`, que plus aucun consommateur ne lit depuis `live-salles-matchmaking`.
- Contrats consommés : `joutio-game-domain`, `joutio-theme-domain`, `joutio-player-domain`,
  `joutio-identity-domain`.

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
  projection serait en retard. Dès qu'une autre recherche a réservé ce ticket comme candidat (`isClaimed`), elle arrête
  ses reprises et attend son `RoomCreatedEvent` ; les réservations passent par un `insert … on conflict do nothing`
  (aucune exception ni log ERROR en cas de course). Métriques : `joutio_matchmaking_wait_seconds`,
  `joutio_matchmaking_outcomes_total`.
