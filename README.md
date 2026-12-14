# LUNEN — E-Ticaret ve Sipariş Yönetim Sistemi (PRJ-5)

Kırklareli Üniversitesi Mühendislik Fakültesi Yazılım Mühendisliği Bölümü **Yazılım Mimarisi ve Tasarımı** dersi dönem projesi kapsamında geliştirilmiş; müşteri mağaza vitrini, dinamik varyantlı ürün kataloğu, adım adım sistem toplama sihirbazı ve rol tabanlı (RBAC) yönetim panelini tek masaüstü uygulamasında birleştiren Java Swing tabanlı E-Ticaret ve Sipariş Yönetim Sistemidir.

---

## 1. Projenin Amacı ve Kapsamı

Uygulama, son kullanıcıların (müşteri ve misafir ziyaretçi) ürünleri kategori, marka, fiyat aralığı ve anahtar kelimeye göre inceleyip sepete ekleyebilmesini, çoklu varyant seçenekleriyle (renk, model, switch vb.) ürün detaylarını görüntüleyebilmesini, 6 temel bileşenden özel bilgisayar sistemi toplayabilmesini ve sipariş süreçlerini takip edebilmesini sağlar. Yetkili personel rolleri ise izin matrisine göre izole edilmiş tam ekran yönetim paneli üzerinden banner, ürün, varyant/stok, kategori, sipariş durum geçişleri ve kullanıcı rollerini yönetir.

### Temel Özellikler

* **Müşteri ve Misafir Vitrin Akışı:**
  * Kayıt olma, giriş yapma, profil bilgilerini güncelleme ve mevcut parola doğrulamalı şifre değiştirme.
  * Kategori, marka, fiyat aralığı ve anlık arama ekranı (`LunenSearchOverlay`) ile ürün filtreleme.
  * Çoklu seçenek grupları, çoklu ürün görselleri, zengin içerik blokları, teknik özellik tablosu ve doğrulanmış alıcı değerlendirmeleri.
  * Sepet yönetimi (adet artırma/azaltma, ürün çıkarma, toplama PC paketi düzenleme, `1.500 TL` üzeri ücretsiz kargo hesabı).
  * Kayıtlı teslimat adresi ekleme/düzenleme, Kredi Kartı veya IBAN ödeme simülasyonu ile sipariş oluşturma.
  * Sipariş detay ve durum geçmişi takibi, uygun aşamalarda sipariş iptali (otomatik stok iadesi ile) ve teslimat adresi güncelleme.
* **Yönetim Paneli ve Operasyon Akışı:**
  * **Genel Bakış:** Canlı satış özeti, sipariş dağılımı ve kritik stok göstergeleri.
  * **Duyuru & Bannerlar:** Hero slider kampanya yönetimi, görselli ürün/kategori hedef seçici ve sıra düzenleme.
  * **Ürün & Stok:** Tek tip ve çoklu varyantlı ürün sihirbazı, varyant başına çoklu görsel eşleştirme, toplu stok/fiyat güncelleme ve kritik stok (`<10`) takibi.
  * **Siparişler:** Müşteri, tarih aralığı ve duruma göre filtreleme, State deseniyle durum ilerletme/iptal, denetim izi (audit log) ve canlı stok/adres değişikliği uyarıları.
  * **Kategoriler & Kullanıcı Yönetimi:** Kategori CRUD işlemleri, yeni personel hesabı oluşturma ve rol/yetki atama.

---

## 2. Kullanıcı Rolleri ve Yetki Matrisi (RBAC)

Sistemde tüm yetkiler `Permission` enum yapısı ve `User` soyut sınıfının alt sınıfları üzerinden polimorfik olarak denetlenir.

| Rol Kodu | Sınıf | Görünen Ad | Yetkiler (`Permission`) |
| :--- | :--- | :--- | :--- |
| `GUEST` | `GuestUser` | Misafir Ziyaretçi | `BROWSE_STORE` (Vitrin, arama ve ürün inceleme) |
| `CUSTOMER` | `Customer` | Müşteri | `BROWSE_STORE`, `SHOP_AND_INTERACT` (Sepet, sipariş, favori, adres, yorum) |
| `EDITOR` | `Editor` | Kampanya Editörü | `BROWSE_STORE`, `MANAGE_BANNERS` |
| `PRODUCT_MANAGER` | `ProductManager` | Katalog Yöneticisi | `BROWSE_STORE`, `MANAGE_PRODUCTS` |
| `ORDER_OPERATOR` | `OrderOperator` | Sipariş Operatörü | `BROWSE_STORE`, `MANAGE_ORDERS` |
| `ADMIN` | `Admin` | Sistem Yöneticisi | Tüm mağaza ve yönetim yetkileri (`MANAGE_BANNERS`, `MANAGE_PRODUCTS`, `MANAGE_ORDERS`, `MANAGE_CATEGORIES`, `MANAGE_USERS`) |

---

## 3. Kullanılan Teknolojiler ve Mimari Yapı

* **Programlama Dili:** Java 17+
* **Kullanıcı Arayüzü (GUI):** Java Swing & FlatLaf modern tema altyapısı
* **Veritabanı ve Kalıcılık:** SQLite (`sqlite-jdbc`), `PRAGMA foreign_keys = ON`, otomatik şema (`schema.sql`) ve başlangıç verisi (`seed.sql`) kurulumu
* **Derleme ve Bağımlılık Yönetimi:** Apache Maven (`pom.xml`)
* **Güvenlik:** `PBKDF2WithHmacSHA256` + 16-byte rastgele salt ile parola özetleme (`PasswordUtil`), oturum tabanlı yetkilendirme (`SessionManager`) ve müşteri veri izolasyonu

### Paket Mimarisi

```text
com.lunen
├── Main.java                 # Uygulama giriş noktası ve çift kabuklu (Vitrin / Yönetim) yönlendirici
├── db/                       # Singleton veritabanı bağlantısı ve şema/seed başlatıcı
├── model/                    # Abstract sınıflar (User, Payment) ve domain modelleri
├── dao/                      # İlişkisel SQLite CRUD ve transaction veri erişim katmanı
├── patterns/
│   ├── builder/              # Builder Pattern (CustomPCBuilder)
│   ├── facade/               # Facade Pattern (CheckoutFacade)
│   ├── factory/              # Factory Pattern (UserFactory, PaymentFactory)
│   ├── observer/             # Observer Pattern (OrderSubject, StockObserver, AuditLogObserver, NotificationObserver)
│   └── state/                # State Pattern (OrderState ve 6 durum sınıfı)
├── security/                 # RBAC izinleri, SessionManager, PasswordUtil, ValidationUtil
└── ui/
    ├── admin/                # Yönetim paneli ekranları (Ürün, Sipariş, Kategori, Banner, Kullanıcı, Dashboard)
    ├── auth/                 # Giriş ve kayıt ekranı
    ├── customer/             # Müşteri vitrin, arama, ürün detay, sepet, ödeme, hesabım ve PC toplama ekranları
    └── theme/                # Özel Swing bileşenleri, ikonlar, görsel ölçekleyici ve responsive yerleşimler
```

---

## 4. Abstract Class ve Tasarım Desenleri

### Abstract Class Kullanımı

1. **`com.lunen.model.User`:** Tüm kullanıcı rolleri için ortak kimlik/iletişim alanlarını ve `hasPermission()`, `canAccessAdminPanel()` ortak davranışlarını tanımlar. `getPermissions()` ve `getRoleDisplayName()` soyut metotları `Customer`, `Admin`, `Editor`, `ProductManager`, `OrderOperator` ve `GuestUser` alt sınıfları tarafından gerçekleştirilir.
2. **`com.lunen.model.Payment`:** Ödeme yöntemleri için tutar doğrulama (`validateAmount`) ve benzersiz referans kodu üretimi (`generateReference`) ortak davranışlarını barındırır. `pay(double)` ve `getMethodName()` soyut metotları `CreditCardPayment` ve `IbanPayment` alt sınıflarında uygulanır.

### Uygulanan Tasarım Desenleri

| Tasarım Deseni | Uygulama Sınıfları | Çözülen Tasarım Problemi ve Amacı |
| :--- | :--- | :--- |
| **Singleton** | `DatabaseConnection`, `SessionManager` | Uygulama genelinde tek SQLite bağlantı yöneticisi ve tek aktif oturum/yetki denetleyicisi sağlar. |
| **Factory** | `UserFactory`, `PaymentFactory` | Rol koduna göre somut `User` alt sınıfının ve ödeme yöntemine göre (`KART`/`IBAN`) somut `Payment` nesnesinin üretimini kapsüller. |
| **Observer** | `OrderSubject`, `OrderObserver`, `StockObserver`, `AuditLogObserver`, `NotificationObserver` | Sipariş oluşturma, durum değişikliği ve iptal olaylarında stok düşümü/iadesi, kritik stok (`<10`) uyarısı, durum geçmişi kaydı ve müşteri bildirimlerini gevşek bağlı biçimde tetikler. |
| **State** | `OrderState`, `OrderStateHelper`, `CreatedState`, `ApprovedState`, `PreparingState`, `ShippedState`, `DeliveredState`, `CancelledState` | 6 sipariş durumunun (`Oluşturuldu`, `Onaylandı`, `Hazırlanıyor`, `Kargoya Verildi`, `Teslim Edildi`, `İptal Edildi`) ileri geçiş ve rol bazlı iptal kurallarını durum nesneleri içinde yönetir. |
| **Builder** *(Ek Desen 1)* | `CustomPCBuilder` (`CustomPCBuild`, `SelectedPart`) | `CPU`, `GPU`, `MOTHERBOARD`, `RAM`, `SSD` ve `CASE_PSU` bileşenlerinden oluşan özel PC paketini adım adım kurar; eksik parça ve stok doğrulaması yapar. |
| **Facade** *(Ek Desen 2)* | `CheckoutFacade` | Ödeme doğrulama, sepet ve toplama PC bütünlük kontrolü, sipariş kaydı, State geçişi ve Observer bildirimlerini tek bir yalın arayüz arkasında orkestre eder. |
| **Null Object** *(Ek Desen 3)* | `GuestUser` (`extends User`), `SessionManager` | Giriş yapmamış ziyaretçilerde `null` kontrollerini azaltır; `SessionManager.loginAsGuest()` üzerinden yalnızca `BROWSE_STORE` yetkisiyle güvenli vitrin gezintisi sunar. |

---

## 5. UML Diyagramları

Projenin Use-Case, ER (Veritabanı İlişki), Class (soyut sınıflar ve desen ilişkileri dahil) ve Sequence diyagramları depoda yer almaktadır:

* [UML ve ER Diyagramları Dokümanı](docs/diagrams/LUNEN_UML_ve_ER_Diyagramlari.md)

---

## 6. Kurulum, Yapılandırma ve Çalıştırma

### Gereksinimler

* **Java Development Kit (JDK):** 17 veya üzeri
* **Apache Maven:** 3.8 veya üzeri

### Çalıştırma Adımları

```bash
# 1. Depoyu klonlayın
git clone <GITHUB_DEPO_BAGLANTISI>
cd eticaret-siparis-yonetim

# 2. Projeyi derleyin ve çalıştırın
mvn clean compile exec:java -Dexec.mainClass="com.lunen.Main"
```

### Veritabanı Yapılandırması

Uygulama ilk kez başlatıldığında `DatabaseInitializer` aracılığıyla proje kök dizininde `lunen.db` SQLite veritabanı otomatik olarak oluşturulur; `src/main/resources/db/schema.sql` ile ilişkisel tablolar kurulur ve `src/main/resources/db/seed.sql` ile başlangıç kataloğu yüklenir. Uygulama kapatılıp yeniden açıldığında tüm kayıtlar yerel veritabanında kalıcı olarak korunur. Veritabanını sıfırlamak için uygulamayı kapatıp `lunen.db` dosyasını silmeniz yeterlidir.

---

## 7. Proje Ekibi

| Ad Soyad | GitHub Profili |
| :--- | :--- |
| Azem Görkem Aygören | https://github.com/A-GorkemDogan |
| Berat Erim | https://github.com/erimberat |