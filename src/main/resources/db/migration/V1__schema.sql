-- Each table belongs to one module. No foreign keys cross module boundaries.

-- catalog
create table catalog_option (
    option_group text    not null,
    code         text    not null,
    label        text    not null,
    position     integer not null,
    primary key (option_group, code)
);

-- locations
create table country (
    code char(2) not null primary key,
    name text not null
);
create table governorate (
    id           text not null primary key,
    country_code char(2) not null references country,
    name         text    not null
);
create table city (
    id             text not null primary key,
    governorate_id text not null references governorate,
    name           text not null
);
create index city_governorate_idx on city (governorate_id);

-- legal
create table legal_document (
    type             text        not null,
    version          text        not null,
    title            text        not null,
    content_markdown text        not null,
    published_at     integer not null,
    primary key (type, version)
);
create table terms_acceptance (
    seller_id   text        not null,
    version     text        not null,
    accepted_at integer not null,
    primary key (seller_id, version)
);

-- identity
create table account (
    id             text not null primary key,
    phone          text unique,
    google_subject text unique,
    email          text,
    created_at     integer not null,
    version        integer     not null,
    password_hash  text,
    check (phone is not null or google_subject is not null or (email is not null and password_hash is not null))
);
create table otp_challenge (
    id                     text not null primary key,
    phone                  text        not null,
    purpose                text        not null,
    accepted_terms_version text,
    channel                text        not null,
    code_hash              text        not null,
    attempts_remaining     integer     not null,
    expires_at             integer not null,
    resend_available_at    integer not null,
    consumed               boolean     not null,
    version                integer     not null
);
create table otp_send (
    id      integer primary key,
    phone   text        not null,
    sent_at integer not null
);
create index otp_send_phone_idx on otp_send (phone, sent_at);
create table refresh_token (
    token_hash text not null primary key,
    seller_id  text        not null,
    family_id  text        not null,
    expires_at integer not null,
    used_at    integer
);
create index refresh_token_family_idx on refresh_token (family_id);

-- onboarding
create table seller_onboarding (
    seller_id                  text not null primary key,
    offering                   text,
    seller_type                text,
    shop_kind                  text,
    shop_name                  text,
    shop_sectors               text,
    shop_formats               text,
    shop_subjects              text,
    shop_services              text,
    shop_fields                text,
    first_name                 text,
    last_name                  text,
    country_code               text,
    governorate_id             text,
    job_title                  text,
    social_media_url           text,
    branch_count               integer,
    tax_card_number            text,
    commercial_register_number text,
    branches_confirmed         boolean not null,
    version                    integer not null,
    review_attempt text references application_round,
    review_outcome text,
    application_id text not null unique,
    front_id text,
    front_key integer,
    back_id text,
    back_key integer,
    submitted_at integer,
    submission_key text,
    constraint front_complete check ((front_id is null) = (front_key is null)),
    constraint back_complete check ((back_id is null) = (back_key is null)),
    constraint submission_complete check (
        (submitted_at is null and submission_key is null) or
        (submitted_at is not null and submission_key is not null and front_id is not null and back_id is not null)
    )
);
create table seller_authorised_brand (
    seller_id             text    not null references seller_onboarding,
    position              integer not null,
    brand_name            text    not null,
    certificate_reference text    not null,
    primary key (seller_id, position)
);
create table seller_branch (
    seller_id       text             not null references seller_onboarding,
    slot            integer          not null,
    name            text,
    latitude        double precision not null,
    longitude       double precision not null,
    governorate_id  text             not null,
    city_id         text             not null,
    address_details text             not null,
    landmark        text,
    phone           text,
    primary key (seller_id, slot)
);

-- Google accounts also carry an email, so only password accounts must be unique by it.
create unique index account_password_email_idx on account (email) where password_hash is not null;

create table review_history (
    attempt text not null,
    version integer not null check (version > 0),
    seller_id text not null,
    kind text not null check (kind in ('APPLICATION', 'PAPER_SIGNATURE')),
    reviewer text,
    outcome text not null,
    reason text,
    recorded_at integer not null,
    primary key (attempt, version),
    check (outcome = 'PENDING' or (reviewer is not null and reason is not null and
        ((kind = 'APPLICATION' and outcome in ('APPROVED', 'FIXES_NEEDED', 'REJECTED'))
        or (kind = 'PAPER_SIGNATURE' and outcome in ('SIGNED', 'COPY_REJECTED')))))
);

alter table otp_challenge add column privacy_version text;

create table privacy_acknowledgement (
    seller_id text not null,
    version text not null,
    acknowledged_at integer not null,
    primary key (seller_id, version)
);

-- Retain the original submission ID as the first review attempt.
create table application_round (
    attempt text not null primary key,
    seller_id text not null references seller_onboarding,
    queued_at integer not null,
    submitted_at integer not null,
    target_at integer,
    second_used boolean not null,
    request_kind text not null,
    request_key text not null,
    request_version integer not null,
    decision_key text,
    unique (seller_id, request_kind, request_key)
);

create index application_queue_order on application_round(queued_at, attempt);
create table application_correction (
    attempt text not null references application_round,
    target text not null,
    reason text not null,
    addressed boolean not null default false,
    primary key (attempt, target)
);

create table agreement_template (
    version text not null primary key,
    agreement text not null,
    refund_version text not null,
    refund_annex text not null,
    offers_version text not null,
    offers_annex text not null,
    published_at integer not null
);

-- Append only. Receipts keep the exact text shown at signing.
create table contract_history (
    seller_id text not null references seller_onboarding,
    version integer not null,
    snapshot text not null check (json_valid(snapshot)),
    command text,
    request_key text,
    recorded_at integer not null,
    primary key (seller_id, version),
    unique (seller_id, command, request_key)
);

create table seller_discount (
    seller_id text not null primary key references seller_onboarding,
    option_code text not null,
    percentage numeric,
    check ((option_code = 'COMBINED' and percentage is null) or
           (option_code in ('PERMANENT', 'FIXED') and percentage is not null and percentage > 0 and percentage <= 100))
);

-- Option lists from the onboarding designs (A07a-A07c, A08a).
insert into catalog_option (option_group, code, label, position) values
    ('MARKET_SECTORS', 'baking_cake_supplies', 'Baking & cake supplies', 1),
    ('MARKET_SECTORS', 'food_ingredients', 'Food ingredients', 2),
    ('MARKET_SECTORS', 'kitchen_equipment', 'Kitchen equipment', 3),
    ('MARKET_SECTORS', 'sundries_haberdashery', 'Sundries & haberdashery', 4),
    ('MARKET_SECTORS', 'yarn_threads', 'Yarn & threads', 5),
    ('MARKET_SECTORS', 'knitting_crochet_supplies', 'Knitting & crochet supplies', 6),
    ('MARKET_SECTORS', 'fabrics_textiles', 'Fabrics & textiles', 7),
    ('MARKET_SECTORS', 'embroidery_supplies', 'Embroidery supplies', 8),
    ('MARKET_SECTORS', 'sewing_tools_machines', 'Sewing tools & machines', 9),
    ('MARKET_SECTORS', 'jewellery_making_supplies', 'Jewellery-making supplies', 10),
    ('MARKET_SECTORS', 'resin_epoxy_supplies', 'Resin & epoxy supplies', 11),
    ('MARKET_SECTORS', 'candle_soap_supplies', 'Candle & soap supplies', 12),
    ('MARKET_SECTORS', 'perfume_cosmetics_supplies', 'Perfume & cosmetics-making supplies', 13),
    ('MARKET_SECTORS', 'packaging_branding', 'Packaging & branding', 14),
    ('MARKET_SECTORS', 'art_painting_supplies', 'Art & painting supplies', 15),
    ('MARKET_SECTORS', 'glues_craft_tools', 'Glues & general craft tools', 16),
    ('MARKET_SECTORS', 'paper_scrapbooking_supplies', 'Paper & scrapbooking supplies', 17),
    ('MARKET_SECTORS', 'leather_supplies', 'Leather supplies', 18),
    ('MARKET_SECTORS', 'wood_woodworking_supplies', 'Wood & woodworking supplies', 19),
    ('MARKET_SECTORS', 'clay_pottery_supplies', 'Clay & pottery supplies', 20),
    ('MARKET_SECTORS', 'dried_flowers_floral_supplies', 'Dried flowers & floral supplies', 21),
    ('MARKET_SECTORS', 'glass_mosaic_supplies', 'Glass & mosaic supplies', 22),
    ('MARKET_SECTORS', 'printing_stamping_supplies', 'Printing & stamping supplies', 23),
    ('MARKET_SECTORS', 'kids_craft_supplies', 'Kids'' craft supplies', 24),
    ('TEACHING_FORMATS', 'workshops', 'Workshops', 1),
    ('TEACHING_FORMATS', 'online_courses', 'Online courses', 2),
    ('TEACHING_FORMATS', 'recorded_video_courses', 'Recorded video courses', 3),
    ('TEACHING_FORMATS', 'private_lessons', 'Private lessons', 4),
    ('TEACHING_FORMATS', 'group_classes', 'Group classes', 5),
    ('TEACHING_FORMATS', 'kids_classes', 'Kids'' classes', 6),
    ('TEACHING_FORMATS', 'live_sessions', 'Live sessions', 7),
    ('TEACHING_FORMATS', 'certified_diploma_programs', 'Certified diploma programs', 8),
    ('TEACHING_FORMATS', 'beginner_starter_kits', 'Beginner starter kits with lessons', 9),
    ('TEACHING_FORMATS', 'masterclasses', 'Masterclasses', 10),
    ('TEACHING_FORMATS', 'mentorship_coaching', 'Mentorship & coaching', 11),
    ('TEACHING_FORMATS', 'business_selling_skills', 'Business & selling skills for makers', 12),
    ('TEACHING_FORMATS', 'product_photography_training', 'Product photography training', 13),
    ('TEACHING_FORMATS', 'corporate_team_building', 'Corporate & team-building workshops', 14),
    ('TEACHING_FORMATS', 'school_summer_camp_programs', 'School & summer camp programs', 15),
    ('TEACHING_FORMATS', 'craft_parties_events', 'Craft parties & events', 16),
    ('TEACHING_FORMATS', 'open_studio_sessions', 'Open studio sessions', 17),
    ('TEACHING_FORMATS', 'patterns_tutorials', 'Patterns & tutorials', 18),
    ('TEACHING_FORMATS', 'consultations', 'Consultations', 19),
    ('TEACHING_SUBJECTS', 'baking_cake_decorating', 'Baking & cake decorating', 1),
    ('TEACHING_SUBJECTS', 'cooking', 'Cooking', 2),
    ('TEACHING_SUBJECTS', 'crochet', 'Crochet', 3),
    ('TEACHING_SUBJECTS', 'knitting', 'Knitting', 4),
    ('TEACHING_SUBJECTS', 'embroidery', 'Embroidery', 5),
    ('TEACHING_SUBJECTS', 'sewing_tailoring', 'Sewing & tailoring', 6),
    ('TEACHING_SUBJECTS', 'macrame', 'Macramé', 7),
    ('TEACHING_SUBJECTS', 'jewellery_making', 'Jewellery making', 8),
    ('TEACHING_SUBJECTS', 'resin_art', 'Resin art', 9),
    ('TEACHING_SUBJECTS', 'candle_making', 'Candle making', 10),
    ('TEACHING_SUBJECTS', 'soap_making', 'Soap making', 11),
    ('TEACHING_SUBJECTS', 'perfume_making', 'Perfume making', 12),
    ('TEACHING_SUBJECTS', 'natural_cosmetics_making', 'Natural cosmetics making', 13),
    ('TEACHING_SUBJECTS', 'drawing_painting', 'Drawing & painting', 14),
    ('TEACHING_SUBJECTS', 'arabic_calligraphy', 'Arabic calligraphy', 15),
    ('TEACHING_SUBJECTS', 'leather_crafting', 'Leather crafting', 16),
    ('TEACHING_SUBJECTS', 'woodworking', 'Woodworking', 17),
    ('TEACHING_SUBJECTS', 'pottery_ceramics', 'Pottery & ceramics', 18),
    ('TEACHING_SUBJECTS', 'floral_arrangement', 'Floral arrangement & dried flowers', 19),
    ('TEACHING_SUBJECTS', 'glass_painting_mosaic', 'Glass painting & mosaic', 20),
    ('TEACHING_SUBJECTS', 'paper_crafts_scrapbooking', 'Paper crafts & scrapbooking', 21),
    ('TEACHING_SUBJECTS', 'printing_stamping', 'Printing & stamping', 22),
    ('TEACHING_SUBJECTS', 'gift_wrapping', 'Gift wrapping', 23),
    ('TEACHING_SUBJECTS', 'kids_crafts', 'Kids'' crafts', 24),
    ('WORKSHOP_SERVICES', 'production_for_makers', 'Production for makers', 1),
    ('WORKSHOP_SERVICES', 'bulk_order_production', 'Bulk order production', 2),
    ('WORKSHOP_SERVICES', 'equipment_rental', 'Equipment rental', 3),
    ('WORKSHOP_SERVICES', 'sample_prototype_making', 'Sample & prototype making', 4),
    ('WORKSHOP_SERVICES', 'laser_cutting_engraving', 'Laser cutting & engraving', 5),
    ('WORKSHOP_SERVICES', 'cnc_cutting', 'CNC cutting', 6),
    ('WORKSHOP_SERVICES', 'printing_on_products', 'Printing on products', 7),
    ('WORKSHOP_SERVICES', 'machine_embroidery', 'Machine embroidery', 8),
    ('WORKSHOP_SERVICES', 'sewing_finishing', 'Sewing & finishing', 9),
    ('WORKSHOP_SERVICES', 'kiln_firing', 'Kiln firing', 10),
    ('WORKSHOP_SERVICES', 'packaging_production', 'Packaging production', 11),
    ('WORKSHOP_SERVICES', 'labels_branding_production', 'Labels & branding production', 12),
    ('WORKSHOP_SERVICES', 'workspace_rental', 'Workspace rental', 13),
    ('WORKSHOP_SERVICES', 'machine_training', 'Machine training', 14),
    ('WORKSHOP_SERVICES', 'repair_maintenance', 'Repair & maintenance', 15),
    ('WORKSHOP_FIELDS', 'sewing_tailoring', 'Sewing & tailoring', 1),
    ('WORKSHOP_FIELDS', 'embroidery', 'Embroidery', 2),
    ('WORKSHOP_FIELDS', 'leather_goods', 'Leather goods', 3),
    ('WORKSHOP_FIELDS', 'carpentry_woodwork', 'Carpentry & woodwork', 4),
    ('WORKSHOP_FIELDS', 'printing', 'Printing', 5),
    ('WORKSHOP_FIELDS', 'packaging', 'Packaging', 6),
    ('WORKSHOP_FIELDS', 'laser_cnc', 'Laser & CNC', 7),
    ('WORKSHOP_FIELDS', 'metal_jewellery', 'Metal & jewellery', 8),
    ('WORKSHOP_FIELDS', 'pottery_ceramics', 'Pottery & ceramics', 9),
    ('WORKSHOP_FIELDS', 'glass', 'Glass', 10),
    ('WORKSHOP_FIELDS', 'resin', 'Resin', 11),
    ('WORKSHOP_FIELDS', 'candles_soap', 'Candles & soap', 12),
    ('WORKSHOP_FIELDS', 'baking_food', 'Baking & food', 13),
    ('JOB_TITLES', 'ceo', 'CEO', 1),
    -- Provisional options pending Q28.
    ('JOB_TITLES', 'owner', 'Owner', 2),
    ('JOB_TITLES', 'founder', 'Founder', 3),
    ('JOB_TITLES', 'general_manager', 'General Manager', 4),
    ('JOB_TITLES', 'sales_manager', 'Sales Manager', 5),
    ('JOB_TITLES', 'instructor', 'Instructor', 6);

insert into country (code, name) values ('EG', 'Egypt');

-- All 27 governorates.
insert into governorate (id, country_code, name) values
    ('gov_cairo', 'EG', 'Cairo'),
    ('gov_giza', 'EG', 'Giza'),
    ('gov_alexandria', 'EG', 'Alexandria'),
    ('gov_aswan', 'EG', 'Aswan'),
    ('gov_asyut', 'EG', 'Asyut'),
    ('gov_beheira', 'EG', 'Beheira'),
    ('gov_beni_suef', 'EG', 'Beni Suef'),
    ('gov_dakahlia', 'EG', 'Dakahlia'),
    ('gov_damietta', 'EG', 'Damietta'),
    ('gov_faiyum', 'EG', 'Faiyum'),
    ('gov_gharbia', 'EG', 'Gharbia'),
    ('gov_ismailia', 'EG', 'Ismailia'),
    ('gov_kafr_el_sheikh', 'EG', 'Kafr El Sheikh'),
    ('gov_luxor', 'EG', 'Luxor'),
    ('gov_matrouh', 'EG', 'Matrouh'),
    ('gov_minya', 'EG', 'Minya'),
    ('gov_monufia', 'EG', 'Monufia'),
    ('gov_new_valley', 'EG', 'New Valley'),
    ('gov_north_sinai', 'EG', 'North Sinai'),
    ('gov_port_said', 'EG', 'Port Said'),
    ('gov_qalyubia', 'EG', 'Qalyubia'),
    ('gov_qena', 'EG', 'Qena'),
    ('gov_red_sea', 'EG', 'Red Sea'),
    ('gov_sharqia', 'EG', 'Sharqia'),
    ('gov_sohag', 'EG', 'Sohag'),
    ('gov_south_sinai', 'EG', 'South Sinai'),
    ('gov_suez', 'EG', 'Suez');

-- Starter list: main districts of Cairo, Giza and Alexandria, main cities elsewhere. Not complete.
insert into city (id, governorate_id, name) values
    ('city_nasr_city', 'gov_cairo', 'Nasr City'),
    ('city_heliopolis', 'gov_cairo', 'Heliopolis'),
    ('city_maadi', 'gov_cairo', 'Maadi'),
    ('city_zamalek', 'gov_cairo', 'Zamalek'),
    ('city_downtown_cairo', 'gov_cairo', 'Downtown Cairo'),
    ('city_garden_city', 'gov_cairo', 'Garden City'),
    ('city_new_cairo', 'gov_cairo', 'New Cairo'),
    ('city_shubra', 'gov_cairo', 'Shubra'),
    ('city_ain_shams', 'gov_cairo', 'Ain Shams'),
    ('city_el_marg', 'gov_cairo', 'El Marg'),
    ('city_el_matareya', 'gov_cairo', 'El Matareya'),
    ('city_mokattam', 'gov_cairo', 'Mokattam'),
    ('city_helwan', 'gov_cairo', 'Helwan'),
    ('city_el_rehab', 'gov_cairo', 'El Rehab'),
    ('city_madinaty', 'gov_cairo', 'Madinaty'),
    ('city_badr_city', 'gov_cairo', 'Badr City'),
    ('city_el_shorouk', 'gov_cairo', 'El Shorouk'),
    ('city_new_administrative_capital', 'gov_cairo', 'New Administrative Capital'),
    ('city_giza', 'gov_giza', 'Giza'),
    ('city_dokki', 'gov_giza', 'Dokki'),
    ('city_mohandessin', 'gov_giza', 'Mohandessin'),
    ('city_agouza', 'gov_giza', 'Agouza'),
    ('city_imbaba', 'gov_giza', 'Imbaba'),
    ('city_haram', 'gov_giza', 'Haram'),
    ('city_faisal', 'gov_giza', 'Faisal'),
    ('city_6th_of_october', 'gov_giza', '6th of October'),
    ('city_sheikh_zayed', 'gov_giza', 'Sheikh Zayed'),
    ('city_hawamdeya', 'gov_giza', 'Hawamdeya'),
    ('city_badrashin', 'gov_giza', 'Badrashin'),
    ('city_montaza', 'gov_alexandria', 'Montaza'),
    ('city_sidi_gaber', 'gov_alexandria', 'Sidi Gaber'),
    ('city_smouha', 'gov_alexandria', 'Smouha'),
    ('city_miami', 'gov_alexandria', 'Miami'),
    ('city_sidi_bishr', 'gov_alexandria', 'Sidi Bishr'),
    ('city_gleem', 'gov_alexandria', 'Gleem'),
    ('city_roushdy', 'gov_alexandria', 'Roushdy'),
    ('city_el_mansheya', 'gov_alexandria', 'El Mansheya'),
    ('city_agami', 'gov_alexandria', 'Agami'),
    ('city_borg_el_arab', 'gov_alexandria', 'Borg El Arab'),
    ('city_aswan', 'gov_aswan', 'Aswan'),
    ('city_asyut', 'gov_asyut', 'Asyut'),
    ('city_damanhour', 'gov_beheira', 'Damanhour'),
    ('city_beni_suef', 'gov_beni_suef', 'Beni Suef'),
    ('city_mansoura', 'gov_dakahlia', 'Mansoura'),
    ('city_damietta', 'gov_damietta', 'Damietta'),
    ('city_faiyum', 'gov_faiyum', 'Faiyum'),
    ('city_tanta', 'gov_gharbia', 'Tanta'),
    ('city_el_mahalla_el_kubra', 'gov_gharbia', 'El Mahalla El Kubra'),
    ('city_ismailia', 'gov_ismailia', 'Ismailia'),
    ('city_kafr_el_sheikh', 'gov_kafr_el_sheikh', 'Kafr El Sheikh'),
    ('city_luxor', 'gov_luxor', 'Luxor'),
    ('city_marsa_matrouh', 'gov_matrouh', 'Marsa Matrouh'),
    ('city_minya', 'gov_minya', 'Minya'),
    ('city_shibin_el_kom', 'gov_monufia', 'Shibin El Kom'),
    ('city_kharga', 'gov_new_valley', 'Kharga'),
    ('city_arish', 'gov_north_sinai', 'Arish'),
    ('city_port_said', 'gov_port_said', 'Port Said'),
    ('city_banha', 'gov_qalyubia', 'Banha'),
    ('city_shubra_el_kheima', 'gov_qalyubia', 'Shubra El Kheima'),
    ('city_qena', 'gov_qena', 'Qena'),
    ('city_hurghada', 'gov_red_sea', 'Hurghada'),
    ('city_zagazig', 'gov_sharqia', 'Zagazig'),
    ('city_10th_of_ramadan', 'gov_sharqia', '10th of Ramadan'),
    ('city_sohag', 'gov_sohag', 'Sohag'),
    ('city_el_tor', 'gov_south_sinai', 'El Tor'),
    ('city_sharm_el_sheikh', 'gov_south_sinai', 'Sharm El Sheikh'),
    ('city_suez', 'gov_suez', 'Suez');
