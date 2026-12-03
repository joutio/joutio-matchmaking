-- Salle et ticket servis tels quels à leurs joueurs, puis tenus à jour par leurs événements.

-- La salle porte aussi la cadence d'appel de l'absent (« wizz ») et le motif d'un échec de préparation.
ALTER TABLE public.room_entry
    ADD COLUMN presence_reminded_by character varying(255),
    ADD COLUMN presence_remindable_at timestamp without time zone,
    ADD COLUMN failure_reason character varying(255);

COMMENT ON COLUMN public.room_entry.version IS 'Séquence du dernier événement de la salle appliqué';

-- Le ticket porte la séquence du dernier événement appliqué.
ALTER TABLE public.matchmaking_entry
    ADD COLUMN version bigint NOT NULL DEFAULT 0;

-- Plus de liste vivante : les salles d'un joueur se lisent une fois.
DROP TABLE public.rooms_by_player_version;
