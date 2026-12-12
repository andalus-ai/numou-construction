-- Pin each durable evidence saga operation to the exact deliverable revision
-- that was recorded before the request was created. Never infer from the mutable
-- current deliverable row: a later revision may have superseded the request.
ALTER TABLE construction_consultancy_evidence_operation
    ADD COLUMN deliverable_revision INTEGER;

UPDATE construction_consultancy_evidence_operation operation
   SET deliverable_revision = (
       SELECT history.revision
         FROM construction_consultancy_deliverable_history history
        WHERE history.tenant_id = operation.tenant_id
          AND history.deliverable_id = operation.deliverable_id
          AND history.occurred_at < operation.created_at
        ORDER BY history.occurred_at DESC, history.sequence_no DESC
        LIMIT 1
   );

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
          FROM construction_consultancy_evidence_operation
         WHERE deliverable_revision IS NULL
    ) THEN
        RAISE EXCEPTION 'existing consultancy evidence operations need manual deliverable-revision reconciliation before this migration can continue';
    END IF;
END;
$$;

ALTER TABLE construction_consultancy_evidence_operation
    ALTER COLUMN deliverable_revision SET NOT NULL;

ALTER TABLE construction_consultancy_evidence_operation
    ADD CONSTRAINT ck_construction_consultancy_evidence_deliverable_revision
    CHECK (deliverable_revision >= 1);
