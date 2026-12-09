-- Once a consultancy deliverable is accepted, its reviewed revision is immutable.
-- Later work must be represented by a new deliverable/revision workflow, never by
-- rewriting the accepted snapshot in place.
CREATE OR REPLACE FUNCTION construction_reject_accepted_consultancy_deliverable_mutation()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.status = 'ACCEPTED' THEN
        RAISE EXCEPTION 'Accepted consultancy deliverables are immutable';
    END IF;

    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_construction_consultancy_deliverable_accepted_immutable
    ON construction_consultancy_deliverable;
CREATE TRIGGER trg_construction_consultancy_deliverable_accepted_immutable
    BEFORE UPDATE OR DELETE ON construction_consultancy_deliverable
    FOR EACH ROW
    EXECUTE FUNCTION construction_reject_accepted_consultancy_deliverable_mutation();
