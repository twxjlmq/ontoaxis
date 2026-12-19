ALTER TABLE ont_automation_step DROP CONSTRAINT ont_automation_step_kind_check;
ALTER TABLE ont_automation_step ADD CONSTRAINT ont_automation_step_kind_check
    CHECK (kind IN ('FUNCTION','ACTION','APPROVAL','NOTIFY','AGENT'));
