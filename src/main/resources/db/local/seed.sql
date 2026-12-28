begin transaction;

-- Placeholder text so sign-up works locally. Real documents must be added by a normal migration.
insert into legal_document (type, version, title, content_markdown, published_at)
values ('SELLER_TERMS', 'local-draft', 'Seller Terms & conditions', 'Local draft only. Lorem ipsum dolor sit amet, consectetur adipiscing elit.', unixepoch('2026-01-01T00:00:00Z') * 1000),
       ('PRIVACY_POLICY', 'local-draft', 'Privacy Policy', 'Local draft only. Lorem ipsum dolor sit amet, consectetur adipiscing elit.', unixepoch('2026-01-01T00:00:00Z') * 1000)
on conflict (type, version) do nothing;

insert into agreement_template values (
    'local-draft', 'Local seller agreement. Lorem ipsum dolor sit amet. For demonstration only.',
    'local-draft', 'Refund annex. Lorem ipsum dolor sit amet.',
    'local-draft', 'Offers and promotion annex. Lorem ipsum dolor sit amet.',
    unixepoch('2026-01-01T00:00:00Z') * 1000
) on conflict do nothing;

-- Keep the seller's saved progress on subsequent starts.
insert into account (id, phone, created_at, version)
values ('00000000-0000-4000-8000-000000000001', '+201000000099', unixepoch() * 1000, 0)
on conflict (id) do nothing;

insert into terms_acceptance (seller_id, version, accepted_at)
values ('00000000-0000-4000-8000-000000000001', 'local-draft', unixepoch() * 1000)
on conflict (seller_id, version) do nothing;

insert into privacy_acknowledgement (seller_id, version, acknowledged_at)
values ('00000000-0000-4000-8000-000000000001', 'local-draft', unixepoch() * 1000)
on conflict (seller_id, version) do nothing;

insert into seller_onboarding (seller_id, application_id, offering, seller_type, shop_kind,
                               shop_name, shop_sectors, branches_confirmed, version)
values ('00000000-0000-4000-8000-000000000001', '00000000-0000-4000-8000-000000000002',
        'MARKET', 'INDIVIDUAL_SELLER', 'MARKET', 'Demo Yarn Shop', '["yarn_threads"]', false, 0)
on conflict (seller_id) do nothing;

commit;
