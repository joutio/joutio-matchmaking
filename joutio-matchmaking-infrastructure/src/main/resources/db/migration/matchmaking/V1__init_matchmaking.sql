-- Joutio matchmaking — schéma initial.

--
-- Name: matchmaking_entry; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.matchmaking_entry (
    matchmaking_id character varying(255) NOT NULL,
    player_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL,
    rating integer NOT NULL,
    languages character varying(64) NOT NULL,
    opponent_id character varying(255),
    room_id character varying(255),
    vs_bot boolean DEFAULT false NOT NULL,
    status character varying(20) NOT NULL,
    created_at timestamp without time zone NOT NULL,
    deadline_at timestamp without time zone NOT NULL,
    updated_at timestamp without time zone NOT NULL,
    CONSTRAINT matchmaking_entry_pkey PRIMARY KEY (matchmaking_id)
);

CREATE INDEX idx_matchmaking_player ON public.matchmaking_entry USING btree (player_id);
CREATE INDEX idx_matchmaking_pool_rating ON public.matchmaking_entry USING btree (topic_id, status, rating, created_at);


--
-- Name: matchmaking_claim; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.matchmaking_claim (
    matchmaking_id character varying(255) NOT NULL,
    claimed_at timestamp without time zone NOT NULL,
    CONSTRAINT matchmaking_claim_pkey PRIMARY KEY (matchmaking_id)
);


--
-- Name: room_entry; Type: TABLE; Schema: public; Owner: -
-- Un défi est une étape de la salle : la salle naît en INVITED, porte son origine (salon privé, défi, revanche,
-- appariement, bot), la partie d'origine d'une revanche et la prochaine relance de l'invitation.
--

CREATE TABLE public.room_entry (
    room_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL,
    initiator_id character varying(255) NOT NULL,
    opponent_id character varying(255),
    participant_id character varying(255),
    game_id character varying(255),
    vs_bot boolean DEFAULT false NOT NULL,
    status character varying(30) NOT NULL,
    created_at timestamp without time zone NOT NULL,
    expires_at timestamp without time zone NOT NULL,
    updated_at timestamp without time zone NOT NULL,
    initiator_present boolean DEFAULT false NOT NULL,
    participant_present boolean DEFAULT false NOT NULL,
    origin character varying(20) NOT NULL,
    source_game_id character varying(255),
    remindable_at timestamp without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT room_entry_pkey PRIMARY KEY (room_id)
);

COMMENT ON COLUMN public.room_entry.version IS 'Séquence du dernier événement de l''agrégat appliqué (RoomResponse.version)';

CREATE INDEX idx_room_initiator ON public.room_entry USING btree (initiator_id);
CREATE INDEX idx_room_opponent ON public.room_entry USING btree (opponent_id);
CREATE INDEX idx_room_participant ON public.room_entry USING btree (participant_id);
CREATE INDEX idx_room_status ON public.room_entry USING btree (status);


--
-- Name: rooms_by_player_version; Type: TABLE; Schema: public; Owner: -
-- Liste des salles d'un joueur (GetRoomsByPlayerQuery) : compteur incrémenté à chaque entrée ou sortie d'une salle.
--

CREATE TABLE public.rooms_by_player_version (
    player_id character varying(255) NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT my_rooms_version_pkey PRIMARY KEY (player_id)
);

COMMENT ON TABLE public.rooms_by_player_version IS 'Version de la liste des salles d''un joueur (GetRoomsByPlayerQuery)';
