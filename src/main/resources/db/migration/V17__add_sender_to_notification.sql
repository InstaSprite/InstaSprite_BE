ALTER TABLE public.notification ADD COLUMN sender_id BIGINT;
ALTER TABLE public.notification ADD CONSTRAINT fk_notification_sender FOREIGN KEY (sender_id) REFERENCES public.member(member_id) ON DELETE SET NULL;
CREATE INDEX idx_notification_sender ON public.notification(sender_id);
