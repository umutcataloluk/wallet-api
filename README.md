# Wallet API

Dijital cüzdan için REST API. Kullanıcılar kayıt olup giriş yapabilir, kendi hesaplarını açabilir, para yatırabilir ve hesaplar arasında transfer yapabilir.
Asıl odak noktası **para hareketlerinin doğruluğu ve güvenliği**. Eşzamanlı isteklerde bakiye bozulmaz, aynı istek tekrar gönderildiğinde para iki kez hareket etmez, her hareket değiştirilemez bir defter kaydı bırakır ve kimse başkasının hesabına erişemez.

![CI](https://github.com/umutcataloluk/wallet-api/actions/workflows/ci.yml/badge.svg)

## Teknolojiler

- **Java 25**, **Spring Boot 4.2** (Web MVC, Data JPA, Validation)
- **Spring Security**: JWT (HS256) ile kimlik doğrulama, BCrypt ile şifre hash'leme
- **PostgreSQL**: tüm veri ve bütünlük kısıtları
- **Flyway**: şema yönetimi (Hibernate yalnızca `validate` modunda, tablolara dokunmaz)
- **Testcontainers + JUnit**: gerçek PostgreSQL üzerinde entegrasyon ve eşzamanlılık testleri

## Öne çıkan tasarım kararları

| Konu | Çözüm |
|---|---|
| **Kimlik doğrulama** | Kayıtta şifre **BCrypt** ile hash'lenir. Girişte 1 saat geçerli bir **JWT** döner; token'ın `sub` alanı kullanıcı id'sidir. `/auth/**` dışındaki her istek `Authorization: Bearer <token>` ister, yoksa `401`. Sunucu oturum tutmaz (stateless). |
| **Yetkilendirme** | Kullanıcı yalnızca **kendi** hesaplarını görebilir ve yalnızca **kendi** hesabından para gönderebilir; aksi hâlde `403`. Hesap sahibi istek gövdesinden değil token'dan alınır, başkası adına hesap açılamaz. |
| **Eşzamanlılık** | Transferde iki hesap da `SELECT ... FOR UPDATE` (pessimistic write lock) ile kilitlenir ve bakiye kilit alınırken veritabanından yeniden okunur. |
| **Deadlock önleme** | Kilitler her zaman **küçük id'den büyüğe** alınır. A→B ve B→A transferleri aynı anda gelse bile döngüsel bekleme oluşmaz. |
| **Idempotency** | `POST /deposits` ve `POST /transfers` bir `Idempotency-Key` başlığı ister. Aynı anahtarla gelen tekrar istek yeni işlem yaratmaz, ilk işlemi döner. Anahtar DB'de `unique`; yarış durumunda kaybeden istek `409` alır. |
| **Çift taraflı kayıt (double-entry)** | Her işlem `ledger_entries` tablosuna iki satır yazar (`-tutar` kaynak, `+tutar` hedef). Bir işlemin satırlarının toplamı her zaman 0'dır. Para yoktan var olmaz. |
| **Kasa hesabı** | Para yatırma da bir transferdir: para `SYSTEM` statülü kasa hesabından kullanıcıya geçer. Böylece sistemdeki toplam para her zaman tutarlıdır. |
| **Atomiklik** | Bakiye güncellemesi, işlem kaydı ve defter satırları tek bir `@Transactional` içinde yazılır. Ya hepsi olur ya hiçbiri. |
| **DB seviyesinde koruma** | `balance >= 0`, `amount > 0` gibi `CHECK` kısıtları uygulama hatasına karşı son savunma hattıdır. |
| **Para tipi** | `numeric(19,4)` + `BigDecimal`. `double` kullanılmaz (yuvarlama hatası). |
| **Hata formatı** | RFC 9457 `ProblemDetail`: `401` kimlik doğrulanamadı, `403` yetki yok, `404` bulunamadı, `409` çakışma, `422` iş kuralı ihlali (yetersiz bakiye, aynı hesaba transfer, farklı para birimi, dondurulmuş hesap). |

## Veri modeli

```
users 1──* accounts 1──* ledger_entries *──1 transactions
```

- `users.password_hash`: BCrypt hash'i; düz metin şifre hiçbir yerde saklanmaz.
- `accounts.status`: `ACTIVE`, `FROZEN`, `CLOSED`, `SYSTEM` (kasa)
- `transactions.type`: `DEPOSIT`, `TRANSFER`
- `ledger_entries`: yalnızca eklenir, asla güncellenmez veya silinmez. `balance_after` ile her satır o anki bakiyeyi gösterir.

## Endpoint'ler

| Metot | Yol | Açıklama | Token |
|---|---|---|---|
| `POST` | `/auth/register` | Kayıt olur (e-posta tekil, `409`) | – |
| `POST` | `/auth/login` | Giriş yapar, JWT döner (`401` hatalı bilgi) | – |
| `GET` | `/users/me` | Kendi kullanıcı bilgileri | ✓ |
| `POST` | `/accounts` | Kendine hesap açar | ✓ |
| `GET` | `/accounts` | Kendi hesaplarını listeler | ✓ |
| `GET` | `/accounts/{id}` | Hesap ve bakiye (yalnızca sahibi) | ✓ |
| `GET` | `/accounts/{id}/ledger` | Hesap ekstresi, en yeni hareket önce (yalnızca sahibi) | ✓ |
| `POST` | `/deposits` | Kendi hesabına para yatırır (`Idempotency-Key` zorunlu) | ✓ |
| `POST` | `/transfers` | Kendi hesabından transfer (`Idempotency-Key` zorunlu) | ✓ |

## Çalıştırma

Gereksinimler: Java 25, PostgreSQL ve `wallet_app` adında boş bir veritabanı.

```bash
export DB_PASSWORD=...                        # veritabanı şifresi
export JWT_SECRET=$(openssl rand -base64 48)  # token imza anahtarı (en az 32 karakter)
./mvnw spring-boot:run
```

Gizli değerler koda veya Git'e yazılmaz; ortam değişkeninden okunur. Flyway ilk açılışta tabloları ve TRY kasa hesabını oluşturur.

### Testler

Docker çalışırken:

```bash
./mvnw test
```

Testcontainers her çalıştırmada geçici bir PostgreSQL başlatır; gerçek veritabanına dokunulmaz. Kapsanan senaryolar:

- **Kimlik doğrulama:** token olmadan veya yanlış şifreyle istek → `401`
- **Hesap sahipliği:** başkasının hesabını görme veya oradan para çekme → `403`
- **Eşzamanlılık:** aynı anda gelen 50 transferde bakiye kuruşu kuruşuna doğru kalır; 100 TL'lik hesaptan aynı anda 30 × 10 TL denendiğinde tam 10 tanesi geçer, bakiye asla eksiye düşmez

## Örnek akış

```bash
# Kayıt ve giriş
curl -X POST localhost:8080/auth/register -H 'Content-Type: application/json' \
  -d '{"fullName":"Ali Yılmaz","email":"ali@test.com","password":"sifre12345"}'
TOKEN=$(curl -s -X POST localhost:8080/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"ali@test.com","password":"sifre12345"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')

# Hesap aç (sahibi token'dan alınır)
curl -X POST localhost:8080/accounts -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"currency":"TRY"}'

# 500 TL yatır (aynı anahtarla tekrar gönderilirse aynı işlem döner)
curl -X POST localhost:8080/deposits -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: dep-001' \
  -d '{"accountId":1,"amount":500}'

# 100 TL transfer
curl -X POST localhost:8080/transfers -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: trf-001' \
  -d '{"fromAccountId":1,"toAccountId":2,"amount":100}'

# Kendi hesapların ve ekstre
curl localhost:8080/accounts -H "Authorization: Bearer $TOKEN"
curl localhost:8080/accounts/1/ledger -H "Authorization: Bearer $TOKEN"
```

Örnek hata yanıtları:

Yetersiz bakiye:

```json
{ "status": 422, "title": "Unprocessable Content", "detail": "Yetersiz bakiye." }
```

Başkasının hesabı:

```json
{ "status": 403, "title": "Forbidden", "detail": "Bu hesap size ait değil." }
```

## Yol haritası

- [x] Kimlik doğrulama (Spring Security + JWT) ve hesap sahipliği kontrolü
- [x] Testcontainers ile entegrasyon testleri (eşzamanlı transfer testi dahil)
- [ ] Ekstre için sayfalama (`Pageable`)
- [ ] OpenAPI / Swagger dokümantasyonu
- [ ] Docker Compose ile tek komutla ayağa kaldırma
- [ ] Çoklu para birimi ve kur dönüşümü