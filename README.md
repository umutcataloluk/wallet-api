# Wallet API

Dijital cüzdan için REST API. Kullanıcılar hesap açabilir, para yatırabilir ve hesaplar arasında transfer yapabilir.
Asıl odak noktası **para hareketlerinin doğruluğu**. Eşzamanlı isteklerde bakiye bozulmaz, aynı istek tekrar gönderildiğinde para iki kez hareket etmez ve her hareket değiştirilemez bir defter kaydı bırakır.

## Teknolojiler

- **Java 25**, **Spring Boot 4.2** (Web MVC, Data JPA, Validation)
- **PostgreSQL**: tüm veri ve bütünlük kısıtları
- **Flyway**: şema yönetimi (Hibernate yalnızca `validate` modunda, tablolara dokunmaz)

## Öne çıkan tasarım kararları

| Konu | Çözüm |
|---|---|
| **Eşzamanlılık** | Transferde iki hesap da `SELECT ... FOR UPDATE` (pessimistic write lock) ile kilitlenir. |
| **Deadlock önleme** | Kilitler her zaman **küçük id'den büyüğe** alınır. A→B ve B→A transferleri aynı anda gelse bile döngüsel bekleme oluşmaz. |
| **Idempotency** | `POST /deposits` ve `POST /transfers` bir `Idempotency-Key` başlığı ister. Aynı anahtarla gelen tekrar istek yeni işlem yaratmaz, ilk işlemi döner. Anahtar DB'de `unique`. Yarış durumunda kaybeden istek `409` alır. |
| **Çift taraflı kayıt (double-entry)** | Her işlem `ledger_entries` tablosuna iki satır yazar (`-tutar` kaynak, `+tutar` hedef). Bir işlemin satırlarının toplamı her zaman 0'dır. Para yoktan var olmaz. |
| **Kasa hesabı** | Para yatırma da bir transferdir: para `SYSTEM` statülü kasa hesabından kullanıcıya geçer. Böylece sistemdeki toplam para her zaman tutarlıdır. |
| **Atomiklik** | Bakiye güncellemesi, işlem kaydı ve defter satırları tek bir `@Transactional` içinde yazılır. Ya hepsi olur ya hiçbiri. |
| **DB seviyesinde koruma** | `balance >= 0`, `amount > 0` gibi `CHECK` kısıtları uygulama hatasına karşı son savunma hattıdır. |
| **Para tipi** | `numeric(19,4)` + `BigDecimal`. `double` kullanılmaz (yuvarlama hatası). |
| **Hata formatı** | RFC 9457 `ProblemDetail`: `404` bulunamadı, `409` çakışma, `422` iş kuralı ihlali (yetersiz bakiye, aynı hesaba transfer, farklı para birimi, dondurulmuş hesap). |

## Veri modeli

```
users 1──* accounts 1──* ledger_entries *──1 transactions
```

- `accounts.status`: `ACTIVE`, `FROZEN`, `CLOSED`, `SYSTEM` (kasa)
- `transactions.type`: `DEPOSIT`, `TRANSFER`
- `ledger_entries`: yalnızca eklenir, asla güncellenmez veya silinmez. `balance_after` ile her satır o anki bakiyeyi gösterir.

## Endpoint'ler

| Metot | Yol | Açıklama |
|---|---|---|
| `GET` | `/users` | Kullanıcıları listeler |
| `POST` | `/users` | Kullanıcı oluşturur (e-posta tekil, `409`) |
| `POST` | `/accounts` | Hesap açar |
| `GET` | `/accounts/{id}` | Hesap ve bakiye |
| `GET` | `/accounts/{id}/ledger` | Hesap ekstresi (en yeni hareket önce) |
| `POST` | `/deposits` | Para yatırır (`Idempotency-Key` zorunlu) |
| `POST` | `/transfers` | Hesaplar arası transfer (`Idempotency-Key` zorunlu) |

## Çalıştırma

Gereksinimler: Java 25, PostgreSQL ve `wallet_app` adında boş bir veritabanı.

```bash
export DB_PASSWORD=...        # şifre koda yazılmaz, ortam değişkeninden okunur
./mvnw spring-boot:run
```

Flyway ilk açılışta tabloları ve TRY kasa hesabını oluşturur.

## Örnek akış

```bash
# Kullanıcı ve hesap
curl -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"fullName":"Ali Yılmaz","email":"ali@test.com"}'
curl -X POST localhost:8080/accounts -H 'Content-Type: application/json' \
  -d '{"userId":1,"currency":"TRY"}'

# 500 TL yatır (aynı anahtarla tekrar gönderilirse aynı işlem döner)
curl -X POST localhost:8080/deposits -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: dep-001' -d '{"accountId":1,"amount":500}'

# 100 TL transfer
curl -X POST localhost:8080/transfers -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: trf-001' -d '{"fromAccountId":1,"toAccountId":2,"amount":100}'

# Ekstre
curl localhost:8080/accounts/1/ledger
```

Yetersiz bakiye örneği:

```json
{ "status": 422, "title": "Unprocessable Content", "detail": "Yetersiz bakiye." }
```

## Yol haritası

- Testcontainers ile entegrasyon testleri (eşzamanlı transfer testi dahil)
- Ekstre için sayfalama (`Pageable`)
- Kimlik doğrulama (Spring Security + JWT), kullanıcı yalnızca kendi hesabını görsün
- OpenAPI / Swagger dokümantasyonu
- Docker Compose ile tek komutla ayağa kaldırma


## Tasarım kararları

- **Double-entry ledger:** Her işlem iki defter kaydı üretir (−tutar / +tutar). Hareketlerin toplamı her zaman bakiyeye eşittir.
- **Atomiklik:** Transferler `@Transactional` içinde çalışır; herhangi bir adım hata verirse tüm işlem geri alınır.
- **Eşzamanlılık:** Hesaplar `SELECT ... FOR UPDATE` ile kilitlenir. Deadlock'u önlemek için kilitler her zaman küçük id'den büyüğe alınır.
- **Idempotency:** `POST /deposits` ve `POST /transfers` istekleri `Idempotency-Key` header'ı ister. Aynı anahtarla tekrar gelen istek yeni işlem açmaz, ilk sonucu döner.
- **Para tipi:** Tutarlar `BigDecimal` / `numeric(19,4)` ile tutulur; kayan nokta (`double`) yuvarlama hataları oluşmaz.
- **Hata yanıtları:** RFC 9457 `ProblemDetail` formatında; 404 (bulunamadı), 409 (çakışma), 422 (iş kuralı ihlali, örn. yetersiz bakiye).

## Yol haritası

- [ ] JWT ile kimlik doğrulama
- [ ] Testcontainers ile entegrasyon testleri
- [ ] Docker Compose ile tek komutla kurulum
- [ ] Çoklu para birimi ve kur dönüşümü
