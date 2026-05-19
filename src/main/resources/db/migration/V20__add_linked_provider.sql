ALTER TABLE member DROP CONSTRAINT IF EXISTS member_provider_chk;
ALTER TABLE member ADD CONSTRAINT member_provider_chk CHECK (member_provider IN ('GOOGLE', 'LOCAL', 'LINKED'));

ALTER TABLE member DROP CONSTRAINT IF EXISTS member_local_auth_req_chk;
ALTER TABLE member ADD CONSTRAINT member_local_auth_req_chk
    CHECK (
        member_provider NOT IN ('LOCAL', 'LINKED')
        OR (member_email IS NOT NULL AND member_password IS NOT NULL)
    );
