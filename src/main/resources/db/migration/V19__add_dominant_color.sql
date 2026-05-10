-- Add dominant color column to member table for profile image
ALTER TABLE public.member
ADD COLUMN member_dominant_color VARCHAR(7);

-- Add dominant color column to post_image table
ALTER TABLE public.post_image
ADD COLUMN post_image_dominant_color VARCHAR(7);
