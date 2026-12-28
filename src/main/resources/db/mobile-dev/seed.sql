begin transaction;

-- Placeholder documents so sign-up and signing work on the test server. Real documents need a normal migration.
insert into legal_document (type, version, title, content_markdown, published_at)
values ('SELLER_TERMS', 'test-draft', 'Seller Terms & conditions', 'Test draft only. Lorem ipsum dolor sit amet, consectetur adipiscing elit.', unixepoch('2026-01-01T00:00:00Z') * 1000),
       ('PRIVACY_POLICY', 'test-draft', 'Privacy Policy', 'Test draft only. Lorem ipsum dolor sit amet, consectetur adipiscing elit.', unixepoch('2026-01-01T00:00:00Z') * 1000)
on conflict (type, version) do nothing;

insert into agreement_template values (
    'test-draft', 'Test seller agreement. Lorem ipsum dolor sit amet. For testing only.',
    'test-draft', 'Refund annex. Lorem ipsum dolor sit amet.',
    'test-draft', 'Offers and promotion annex. Lorem ipsum dolor sit amet.',
    unixepoch('2026-01-01T00:00:00Z') * 1000
) on conflict do nothing;

commit;
