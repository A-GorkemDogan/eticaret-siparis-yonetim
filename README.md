# LUNEN — E-Ticaret ve Sipariş Yönetim Sistemi (PRJ-5)

Kırklareli Üniversitesi Mühendislik Fakültesi Yazılım Mühendisliği Bölümü **Yazılım Mimarisi ve Tasarımı** dersi dönem projesi kapsamında geliştirilmiş; müşteri mağaza vitrini, dinamik varyantlı ürün kataloğu, 6 bileşenli özel PC toplama sihirbazı ve rol tabanlı (RBAC) yönetim panelini tek masaüstü uygulamasında birleştiren Java Swing tabanlı E-Ticaret ve Sipariş Yönetim Sistemidir.

---

## 1. Projenin Amacı ve Kapsamı

Uygulama; son kullanıcıların (müşteri ve misafir ziyaretçi) ürünleri kategori, marka, fiyat aralığı ve anahtar kelimeye göre inceleyip sepete ekleyebilmesini, çoklu varyant seçenekleriyle (renk, model, switch vb.) ürün detaylarını görüntüleyebilmesini, 6 temel donanım bileşeninden özel bilgisayar sistemi toplayabilmesini ve sipariş süreçlerini takip edebilmesini sağlar. Yetkili personel rolleri ise izin matrisine göre izole edilmiş tam ekran yönetim paneli üzerinden banner, ürün, varyant/stok, kategori, sipariş durum geçişleri ve kullanıcı rollerini yönetir.

### Temel Özellikler

- **Müşteri ve Misafir Vitrin Akışı:**
  - Kayıt olma, giriş yapma, profil bilgilerini güncelleme ve mevcut parola doğrulamalı şifre değiştirme.
  - Kategori, marka, fiyat aralığı, renk, stok durumu ve Spotlight anlık arama katmanı (`LunenSearchOverlay`) ile ürün filtreleme.
  - Çoklu seçenek grupları, çoklu ürün görselleri, zengin içerik blokları, teknik özellik tablosu, favoriler ve doğrulanmış alıcı değerlendirmeleri.
  - Sepet yönetimi (adet artırma/azaltma, ürün çıkarma, toplama PC paketi yönetimi, `1.500 TL` üzeri ücretsiz kargo / altı sabit `79,90 TL` kargo hesabı).
  - Çoklu teslimat adresi ekleme/düzenleme, Kredi Kartı veya IBAN ödeme simülasyonu ile atomik sipariş oluşturma.
  - Sipariş detay ve durum zaman çizelgesi takibi, kargo öncesi adres güncelleme, `CREATED`/`APPROVED` aşamalarında sipariş iptali (otomatik stok iadesi ile) ve canlı müşteri bildirimleri.
- **Yönetim Paneli ve Operasyon Akışı:**
  - **Genel Bakış:** Canlı ciro özeti, onay bekleyen siparişler, kritik stok (`<10`) ve müşteri adres değişikliği uyarıları, yorum moderasyonu.
  - **Duyuru & Bannerlar:** Hero slider kampanya yönetimi, görselli ürün/kategori hedef seçici, gösterim sırası ve aktif/pasif yayın kontrolü.
  - **Ürün & Stok:** 6 adımlı yeni ürün oluşturma ve kombinasyon sihirbazı, varyant başına çoklu görsel eşleştirme, toplu stok/fiyat güncelleme ve kritik stok takibi.
  - **Siparişler:** Müşteri, tarih aralığı ve duruma göre filtreleme, State deseniyle kontrollü durum ilerletme/iptal, denetim izi (`order_status_history`) ve canlı operasyon uyarıları.
  - **Kategoriler & Kullanıcı Yönetimi:** Kategori ekleme/güncelleme, yeni personel hesabı oluşturma ve rol/yetki atama.
- **Veri Koruma (Soft-Delete ve Snapshot):**
  - Yönetim tarafında ürün, varyant, kategori, kampanya bannerı ve yorum kayıtları fiziksel olarak silinmez; `is_active = 0` ile pasife alınır ve gerektiğinde yeniden aktif edilebilir. Müşteri tarafındaki adres silme işlemi de arka planda kaydı pasife çeker.
  - Sipariş anında ürün adı, varyant adı, birim fiyat ve teslimat adresi anlık kopya (`snapshot`) olarak saklanır; katalog veya adres güncellemeleri geçmiş siparişleri bozmaz.

---

## 2. Kullanıcı Rolleri ve Yetki Matrisi (RBAC)

Sistemde tüm yetkiler `Permission` enum yapısı ve `User` soyut sınıfının alt sınıfları üzerinden polimorfik olarak denetlenir.

| Rol Kodu | Sınıf | Görünen Ad | Yetkiler (`Permission`) |
| :--- | :--- | :--- | :--- |
| `GUEST` | `GuestUser` | Misafir Ziyaretçi | `BROWSE_STORE` (Vitrin, arama, PC sihirbazı ve ürün inceleme) |
| `CUSTOMER` | `Customer` | Müşteri | `BROWSE_STORE`, `SHOP_AND_INTERACT` (Sepet, sipariş, favori, adres, yorum) |
| `EDITOR` | `Editor` | Kampanya Editörü | `BROWSE_STORE`, `MANAGE_BANNERS` |
| `PRODUCT_MANAGER` | `ProductManager` | Katalog Yöneticisi | `BROWSE_STORE`, `MANAGE_PRODUCTS`, `MANAGE_CATEGORIES` |
| `ORDER_OPERATOR` | `OrderOperator` | Sipariş Operatörü | `BROWSE_STORE`, `MANAGE_ORDERS` |
| `ADMIN` | `Admin` | Sistem Yöneticisi | Tüm mağaza ve yönetim yetkileri (`MANAGE_BANNERS`, `MANAGE_PRODUCTS`, `MANAGE_ORDERS`, `MANAGE_CATEGORIES`, `MANAGE_USERS`) |

---

## 3. Kullanılan Teknolojiler ve Mimari Yapı

- **Programlama Dili:** Java (JDK 17+ / Java 25 ile geliştirildi ve test edildi)
- **Kullanıcı Arayüzü (GUI):** Java Swing & FlatLaf modern tema altyapısı
- **Veritabanı ve Kalıcılık:** SQLite (`sqlite-jdbc`), 20 tablo / 28 ilişkili şema, `PRAGMA foreign_keys = ON`, otomatik şema (`schema.sql`), başlangıç verisi (`seed.sql`) ve kayıpsız legacy migrasyon (`DatabaseInitializer`)
- **Derleme ve Bağımlılık Yönetimi:** Apache Maven (`pom.xml`)
- **Güvenlik:** `PBKDF2WithHmacSHA256` + 16-byte rastgele salt ile parola özetleme (`PasswordUtil`), parametreli `PreparedStatement`, oturum tabanlı yetkilendirme (`SessionManager`) ve müşteri veri izolasyonu

### Paket Mimarisi

```text
com.lunen
├── Main.java                 # Uygulama giriş noktası ve çift kabuklu (Vitrin / Yönetim) yönlendirici
├── db/                       # Singleton veritabanı bağlantısı ve şema/seed/migrasyon başlatıcı
├── model/                    # Abstract sınıflar (User, Payment) ve domain modelleri
├── dao/                      # İlişkisel SQLite CRUD, Soft-Delete ve transaction veri erişim katmanı
├── patterns/
│   ├── builder/              # Builder Pattern (CustomPCBuilder)
│   ├── facade/               # Facade Pattern (CheckoutFacade)
│   ├── factory/              # Factory Pattern (UserFactory, PaymentFactory)
│   ├── observer/             # Observer Pattern (OrderSubject, StockObserver, AuditLogObserver, NotificationObserver)
│   └── state/                # State Pattern (OrderState ve 6 durum sınıfı)
├── security/                 # RBAC izinleri, SessionManager, PasswordUtil, ValidationUtil
└── ui/
    ├── admin/                # Yönetim paneli ekranları (Dashboard, Ürün, Sipariş, Kategori, Banner, Kullanıcı)
    ├── auth/                 # Giriş ve kayıt ekranı
    ├── customer/             # Müşteri vitrin, arama, ürün detay, sepet, ödeme, hesabım ve PC toplama ekranları
    └── theme/                # Özel Swing bileşenleri, ikonlar, görsel ölçekleyici ve responsive yerleşimler
```

---

## 4. Abstract Class ve Tasarım Desenleri

### Abstract Class Kullanımı

1. **`com.lunen.model.User`:** Tüm kullanıcı rolleri için ortak kimlik/iletişim alanlarını ve `hasPermission()`, `canAccessAdminPanel()`, `isGuest()` ortak davranışlarını tanımlar. `getPermissions()` ve `getRoleDisplayName()` soyut metotları `Customer`, `Admin`, `Editor`, `ProductManager`, `OrderOperator` ve `GuestUser` alt sınıfları tarafından gerçekleştirilir.
2. **`com.lunen.model.Payment`:** Ödeme yöntemleri için tutar doğrulama (`validateAmount`) ve benzersiz referans kodu üretimi (`generateReference`) ortak davranışlarını barındırır. `pay(double)` ve `getMethodName()` soyut metotları `CreditCardPayment` ve `IbanPayment` alt sınıflarında uygulanır.

### Uygulanan Tasarım Desenleri

| Tasarım Deseni | Uygulama Sınıfları | Çözülen Tasarım Problemi ve Amacı |
| :--- | :--- | :--- |
| **Singleton** | `DatabaseConnection`, `SessionManager` | Uygulama genelinde tek SQLite bağlantı yöneticisi ve tek aktif oturum/yetki denetleyicisi sağlar. |
| **Factory** | `UserFactory`, `PaymentFactory` | Rol koduna göre somut `User` alt sınıfının ve ödeme yöntemine göre (`KART`/`IBAN`) somut `Payment` nesnesinin üretimini kapsüller. |
| **Observer** | `OrderSubject`, `OrderObserver`, `StockObserver`, `AuditLogObserver`, `NotificationObserver` | Sipariş oluşturma, durum değişikliği ve iptal olaylarında stok düşümü/iadesi, kritik stok (`<10`) uyarısı, durum geçmişi kaydı ve müşteri bildirimlerini gevşek bağlı biçimde tetikler. |
| **State** | `OrderState`, `OrderStateHelper`, `CreatedState`, `ApprovedState`, `PreparingState`, `ShippedState`, `DeliveredState`, `CancelledState` | 6 sipariş durumunun (`CREATED`, `APPROVED`, `PREPARING`, `SHIPPED`, `DELIVERED`, `CANCELLED`) ileri geçiş, rol bazlı iptal ve terminal durum kurallarını durum nesneleri içinde yönetir. |
| **Builder** *(Ek Desen 1)* | `CustomPCBuilder` (`CustomPCBuild`, `SelectedPart`) | `CPU`, `GPU`, `MOTHERBOARD`, `RAM`, `SSD` ve `CASE_PSU` bileşenlerinden oluşan özel PC paketini adım adım kurar; eksik parça ve stok doğrulaması yapar. |
| **Facade** *(Ek Desen 2)* | `CheckoutFacade` | Ödeme doğrulama, sepet ve toplama PC bütünlük kontrolü, atomik sipariş kaydı, State geçişi ve Observer bildirimlerini tek bir yalın arayüz arkasında orkestre eder. |
| **Null Object** *(Ek Desen 3)* | `GuestUser` (`extends User`), `SessionManager` | Giriş yapmamış ziyaretçilerde `null` kontrollerini azaltır; `SessionManager.loginAsGuest()` üzerinden yalnızca `BROWSE_STORE` yetkisiyle güvenli vitrin gezintisi sunar. |

---

## 5. Dokümantasyon ve UML / ER Diyagramları

Projenin kapsamlı teknik raporu ve tüm mimari diyagramları `docs/` klasöründe yer almaktadır:

- **[Proje Raporu (PDF)](docs/Yazilim_Mimarisi_ve_Tasarimi_Odev_Raporu.pdf)** — Proje kapsamı, iş kuralları, RBAC matrisi, 20 tabloluk veritabanı tasarımı, soyut sınıflar, 7 tasarım deseninin gerekçeleri, 20 uygulama ekran görüntüsü ve kurulum yönergeleri.
- **[UML ve ER Diyagramları (PDF)](docs/LUNENUML.drawio.pdf)** — Varlık-İlişki (ER) Diyagramı (20 tablo, 28 ilişki, Soft-Delete destekli), Class Diyagramı, Sipariş Durum Makinesi (State Machine), Use-Case Diyagramı ve 2 adet Sequence Diyagramı (`CheckoutFacade` & `AdminOrderPanel`).

---

## 6. Kurulum, Yapılandırma ve Çalıştırma

### Gereksinimler

- **Java Development Kit (JDK):** 17 veya üzeri *(geliştirme ortamı: JDK 25)*
- **Apache Maven:** 3.8 veya üzeri

### Çalıştırma Adımları

```bash
# 1. Depoyu klonlayın
git clone [https://github.com/A-GorkemDogan/eticaret-siparis-yonetim.git](https://github.com/A-GorkemDogan/eticaret-siparis-yonetim.git)
cd eticaret-siparis-yonetim

# 2. Projeyi derleyin ve çalıştırın
mvn clean compile exec:java -Dexec.mainClass="com.lunen.Main"
```

### Veritabanı Yapılandırması

Uygulama ilk kez başlatıldığında `DatabaseInitializer` aracılığıyla proje kök dizininde `lunen.db` SQLite veritabanı otomatik olarak oluşturulur; `src/main/resources/db/schema.sql` ile 20 ilişkisel tablo kurulur ve `src/main/resources/db/seed.sql` ile başlangıç kataloğu ile örnek kullanıcı hesapları yüklenir. Mevcut eski veritabanlarında eksik sütunlar açılışta otomatik migrasyonla kayıpsız güncellenir. Veritabanını sıfırlamak için uygulamayı kapatıp `lunen.db` dosyasını silmeniz yeterlidir.

---

## 7. Proje Ekibi

| Ad Soyad | Öğrenci No | GitHub Profili |
| :--- | :---: | :--- |
| Azem Görkem Aygören | 1240505069 | [@A-GorkemDogan](https://github.com/A-GorkemDogan) |
| Berat Erim | 1240505021 | [@erimberat](https://github.com/erimberat) |