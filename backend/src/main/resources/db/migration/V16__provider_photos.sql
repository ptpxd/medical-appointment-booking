-- Rendelőfotók metaadatai; maguk a képek a booking.uploads.dir mappában vannak (<profil>/<fotó>.<kiterjesztés>).
CREATE TABLE provider_photo (
 id uuid PRIMARY KEY,
 provider_profile_id uuid NOT NULL REFERENCES provider_profile(id),
 content_type varchar(20) NOT NULL CHECK (content_type IN ('image/jpeg', 'image/png', 'image/webp')),
 size_bytes integer NOT NULL CHECK (size_bytes BETWEEN 1 AND 5242880),
 caption varchar(200),
 sort_order integer NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX provider_photo_order_idx ON provider_photo (provider_profile_id, sort_order);
