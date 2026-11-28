insert into users (full_name, email)
select 'Banka Kasası', 'kasa@wallet.local'
where not exists (select 1 from users where email = 'kasa@wallet.local');

insert into accounts (user_id, currency, balance, status, name)
select id, 'TRY', 1000000000, 'SYSTEM', 'Kasa'
from users
where email = 'kasa@wallet.local'
  and not exists (select 1 from accounts where status = 'SYSTEM' and currency = 'TRY');