alter table messages add column is_demo_reply boolean not null default false;
create index demo_reply_rate on messages(thread_id,sent_at) where is_demo_reply;
create table demo_reply_job (
 source_id bigint primary key references messages(id) on delete cascade,
 thread_id uuid not null references threads(id) on delete cascade,
 replier uuid not null, due_at timestamptz not null,
 completed boolean not null default false,
 template_id integer references demo_reply_template(id),
 reply_id bigint references messages(id) on delete set null
);
create index demo_reply_due on demo_reply_job(due_at) where not completed;
