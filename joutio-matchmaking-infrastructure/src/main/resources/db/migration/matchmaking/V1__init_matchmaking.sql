-- Schéma de joutio-matchmaking : migrations compressées à la remise à zéro de la prod (2026-12-23).
-- Tables Axon (V0) fournies par le SDK. Une évolution ajoute une migration V2, V3…

CREATE TABLE challenge_entry (
    challenge_id character varying(255) NOT NULL,
    challenger_id character varying(255) NOT NULL,
    opponent_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL,
    source_game_id character varying(255),
    status character varying(20) NOT NULL,
    room_id character varying(255),
    cancel_reason character varying(30),
    expires_at timestamp without time zone NOT NULL,
    remindable_at timestamp without time zone,
    created_at timestamp without time zone NOT NULL,
    updated_at timestamp without time zone NOT NULL,
    version bigint NOT NULL
);

CREATE TABLE cmd_block (
    blocker_id character varying(255) NOT NULL,
    blocked_id character varying(255) NOT NULL
);

CREATE TABLE cmd_game_seat (
    game_id character varying(255) NOT NULL,
    player1_id character varying(255) NOT NULL,
    player2_id character varying(255) NOT NULL,
    player2_bot boolean NOT NULL
);

CREATE TABLE cmd_open_challenge (
    challenge_id character varying(255) NOT NULL,
    challenger_id character varying(255) NOT NULL,
    opponent_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL
);

CREATE TABLE cmd_open_room (
    room_id character varying(255) NOT NULL,
    initiator_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL,
    origin character varying(20) NOT NULL
);

CREATE TABLE cmd_player_account (
    player_id character varying(255) NOT NULL,
    deleted boolean NOT NULL,
    suspended boolean NOT NULL,
    suspended_until timestamp without time zone
);

CREATE TABLE cmd_player_language (
    player_id character varying(255) NOT NULL,
    language character varying(10) NOT NULL
);

CREATE TABLE cmd_player_plan (
    player_id character varying(255) NOT NULL,
    plan character varying(20) NOT NULL
);

CREATE TABLE cmd_player_profile (
    player_id character varying(255) NOT NULL,
    pseudonym character varying(255) NOT NULL
);

CREATE TABLE cmd_player_rating (
    player_id character varying(255) NOT NULL,
    rating integer NOT NULL,
    recorded_at timestamp without time zone NOT NULL
);

CREATE TABLE cmd_player_topic_xp (
    player_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL,
    game_id character varying(255) NOT NULL,
    xp integer NOT NULL
);

CREATE TABLE cmd_topic (
    topic_id character varying(255) NOT NULL,
    published boolean NOT NULL
);

CREATE TABLE cmd_topic_question (
    question_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL,
    languages jsonb NOT NULL,
    approved boolean NOT NULL
);

CREATE TABLE matchmaking_claim (
    matchmaking_id character varying(255) NOT NULL,
    claimed_at timestamp without time zone NOT NULL
);

CREATE TABLE matchmaking_entry (
    matchmaking_id character varying(255) NOT NULL,
    player_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL,
    rating integer NOT NULL,
    languages character varying(64) NOT NULL,
    opponent_id character varying(255),
    room_id character varying(255),
    status character varying(20) NOT NULL,
    created_at timestamp without time zone NOT NULL,
    deadline_at timestamp without time zone NOT NULL,
    updated_at timestamp without time zone NOT NULL,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE room_entry (
    room_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL,
    origin character varying(20) NOT NULL,
    bot_difficulty character varying(10),
    source_game_id character varying(255),
    status character varying(30) NOT NULL,
    game_id character varying(255),
    created_at timestamp without time zone NOT NULL,
    expires_at timestamp without time zone NOT NULL,
    failure_reason character varying(50),
    updated_at timestamp without time zone NOT NULL,
    version bigint NOT NULL
);

CREATE TABLE room_participant (
    id character varying(511) NOT NULL,
    room_id character varying(255) NOT NULL,
    player_id character varying(255) NOT NULL,
    "position" integer NOT NULL,
    role character varying(20) NOT NULL,
    present boolean NOT NULL,
    remindable_at timestamp without time zone
);

ALTER TABLE challenge_entry
    ADD CONSTRAINT challenge_entry_pkey PRIMARY KEY (challenge_id);

ALTER TABLE cmd_block
    ADD CONSTRAINT cmd_block_pkey PRIMARY KEY (blocker_id, blocked_id);

ALTER TABLE cmd_game_seat
    ADD CONSTRAINT cmd_game_seat_pkey PRIMARY KEY (game_id);

ALTER TABLE cmd_open_challenge
    ADD CONSTRAINT cmd_open_challenge_pkey PRIMARY KEY (challenge_id);

ALTER TABLE cmd_open_room
    ADD CONSTRAINT cmd_open_room_pkey PRIMARY KEY (room_id);

ALTER TABLE cmd_player_account
    ADD CONSTRAINT cmd_player_account_pkey PRIMARY KEY (player_id);

ALTER TABLE cmd_player_language
    ADD CONSTRAINT cmd_player_language_pkey PRIMARY KEY (player_id);

ALTER TABLE cmd_player_plan
    ADD CONSTRAINT cmd_player_plan_pkey PRIMARY KEY (player_id);

ALTER TABLE cmd_player_profile
    ADD CONSTRAINT cmd_player_profile_pkey PRIMARY KEY (player_id);

ALTER TABLE cmd_player_rating
    ADD CONSTRAINT cmd_player_rating_pkey PRIMARY KEY (player_id);

ALTER TABLE cmd_player_topic_xp
    ADD CONSTRAINT cmd_player_topic_xp_pkey PRIMARY KEY (player_id, topic_id, game_id);

ALTER TABLE cmd_topic
    ADD CONSTRAINT cmd_topic_pkey PRIMARY KEY (topic_id);

ALTER TABLE cmd_topic_question
    ADD CONSTRAINT cmd_topic_question_pkey PRIMARY KEY (question_id);

ALTER TABLE matchmaking_claim
    ADD CONSTRAINT matchmaking_claim_pkey PRIMARY KEY (matchmaking_id);

ALTER TABLE matchmaking_entry
    ADD CONSTRAINT matchmaking_entry_pkey PRIMARY KEY (matchmaking_id);

ALTER TABLE room_entry
    ADD CONSTRAINT room_entry_pkey PRIMARY KEY (room_id);

ALTER TABLE room_participant
    ADD CONSTRAINT room_participant_pkey PRIMARY KEY (id);

CREATE INDEX idx_challenge_challenger ON challenge_entry USING btree (challenger_id);

CREATE INDEX idx_challenge_opponent ON challenge_entry USING btree (opponent_id);

CREATE INDEX idx_challenge_status_expires ON challenge_entry USING btree (status, expires_at);

CREATE INDEX idx_challenge_status_updated ON challenge_entry USING btree (status, updated_at);

CREATE INDEX idx_cmd_block_blocked ON cmd_block USING btree (blocked_id);

CREATE INDEX idx_cmd_game_seat_player1 ON cmd_game_seat USING btree (player1_id);

CREATE INDEX idx_cmd_game_seat_player2 ON cmd_game_seat USING btree (player2_id);

CREATE INDEX idx_cmd_open_challenge_challenger ON cmd_open_challenge USING btree (challenger_id);

CREATE INDEX idx_cmd_open_challenge_opponent ON cmd_open_challenge USING btree (opponent_id);

CREATE INDEX idx_cmd_open_room_initiator ON cmd_open_room USING btree (initiator_id);

CREATE INDEX idx_cmd_topic_question_topic ON cmd_topic_question USING btree (topic_id);

CREATE INDEX idx_matchmaking_player ON matchmaking_entry USING btree (player_id);

CREATE INDEX idx_matchmaking_pool_rating ON matchmaking_entry USING btree (topic_id, status, rating, created_at);

CREATE INDEX idx_room_participant_player ON room_participant USING btree (player_id);

CREATE INDEX idx_room_participant_room ON room_participant USING btree (room_id);

CREATE INDEX idx_room_status_expires ON room_entry USING btree (status, expires_at);

CREATE INDEX idx_room_status_updated ON room_entry USING btree (status, updated_at);

ALTER TABLE room_participant
    ADD CONSTRAINT room_participant_room_fkey FOREIGN KEY (room_id) REFERENCES room_entry(room_id) ON DELETE CASCADE;
