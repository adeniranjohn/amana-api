-- Three roles: EMPLOYER, OPERATOR and MANAGER. Existing admins become platform managers.
UPDATE app_user SET role = 'MANAGER' WHERE role = 'ADMIN';

-- Managers deactivate operators instead of deleting them, so their past work keeps its name.
ALTER TABLE app_user ADD COLUMN active BOOLEAN DEFAULT TRUE NOT NULL;

-- How the employer wants to be contacted, and the operator's follow-up.
ALTER TABLE hire_request ADD COLUMN contact_preference VARCHAR(16) DEFAULT 'EMAIL' NOT NULL;
ALTER TABLE hire_request ADD COLUMN followed_up_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE hire_request ADD COLUMN followed_up_by VARCHAR(255);
ALTER TABLE hire_request ADD COLUMN follow_up_note VARCHAR(2000);
