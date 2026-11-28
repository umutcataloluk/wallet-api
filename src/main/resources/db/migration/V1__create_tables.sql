-- =============================================
-- Dijital Cüzdan - Veritabanı Şeması
-- Sıra önemli: Her tablo, kendinden önce oluşturulan tablolara bağlanır.
-- =============================================

-- Kullanıcılar: Sisteme kayıtlı kişiler (bankanın kasası dahil)
create table users (
    id          bigserial primary key,
    full_name   varchar(100) not null,
    email       varchar(255) not null unique,
    created_at  timestamptz not null default now()
);

-- Hesaplar: Bir kullanıcının birden fazla hesabı olabilir (Ana hesap, Tatil hesabı...)
create table accounts (
    id          bigserial primary key,
    user_id     bigint not null references users(id),
    currency    char(3) not null,
    balance     numeric(19,4) not null default 0 check (balance >= 0),
    status      varchar(20) not null default 'ACTIVE',
    created_at  timestamptz not null default now(),
    name        varchar(50) not null default 'Ana hesap'
);

-- İşlemler: Her para hareketinin kaydı (DEPOSIT veya TRANSFER)
create table transactions (
    id               bigserial primary key,
    type             varchar(20) not null,
    from_account_id  bigint references accounts(id),
    to_account_id    bigint not null references accounts(id),
    amount           numeric(19,4) not null check (amount > 0),
    currency         char(3) not null,
    status           varchar(20) not null default 'PENDING',
    idempotency_key  varchar(64) not null unique,
    created_at       timestamptz not null default now()
);

-- Hareket kayıtları (ledger): Her işlemin her hesaba etkisi.
-- Bir işlemin kayıtlarının toplamı her zaman 0 olmalı (çift taraflı kayıt).
-- Bu kayıtlar asla değiştirilmez veya silinmez.
create table ledger_entries (
    id              bigserial primary key,
    transaction_id  bigint not null references transactions(id),
    account_id      bigint not null references accounts(id),
    amount          numeric(19,4) not null check (amount <> 0),
    balance_after   numeric(19,4) not null,
    created_at      timestamptz not null default now()
);