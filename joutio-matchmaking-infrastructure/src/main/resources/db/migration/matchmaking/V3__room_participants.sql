-- Les joueurs d'une salle deviennent des lignes : un participant par joueur, avec son rôle, sa présence et la cadence
-- de son appel de l'absent. Plus de session dans la salle. Les salles sont éphémères : la table est recréée.
DROP TABLE public.room_entry;

CREATE TABLE public.room_entry (
    room_id character varying(255) NOT NULL,
    topic_id character varying(255) NOT NULL,
    origin character varying(20) NOT NULL,
    bot_difficulty character varying(10),
    source_game_id character varying(255),
    status character varying(30) NOT NULL,
    game_id character varying(255),
    created_at timestamp without time zone NOT NULL,
    expires_at timestamp without time zone NOT NULL,
    remindable_at timestamp without time zone,
    failure_reason character varying(50),
    updated_at timestamp without time zone NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT room_entry_pkey PRIMARY KEY (room_id)
);

COMMENT ON COLUMN public.room_entry.version IS 'Séquence du dernier événement de la salle appliqué';

CREATE INDEX idx_room_status_expires ON public.room_entry USING btree (status, expires_at);
CREATE INDEX idx_room_status_updated ON public.room_entry USING btree (status, updated_at);

CREATE TABLE public.room_participant (
    id character varying(511) NOT NULL,
    room_id character varying(255) NOT NULL,
    player_id character varying(255) NOT NULL,
    position integer NOT NULL,
    role character varying(20) NOT NULL,
    present boolean NOT NULL,
    remindable_at timestamp without time zone,
    CONSTRAINT room_participant_pkey PRIMARY KEY (id),
    CONSTRAINT room_participant_room_fkey FOREIGN KEY (room_id) REFERENCES public.room_entry (room_id) ON DELETE CASCADE
);

CREATE INDEX idx_room_participant_room ON public.room_participant USING btree (room_id);
CREATE INDEX idx_room_participant_player ON public.room_participant USING btree (player_id);

-- Une recherche n'aboutit plus contre le bot.
ALTER TABLE public.matchmaking_entry DROP COLUMN vs_bot;
