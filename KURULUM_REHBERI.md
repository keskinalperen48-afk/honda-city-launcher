# Honda City 2008 — For-X Android Multimedya Launcher Kurulum Rehberi

Bu proje, 2008 model şampanya rengi Honda City aracınız ve **For-X Android multimedya ekranınız** için özel olarak hazırlanmış tam ekran bir Android Launcher uygulamasıdır.

## Yöntem 1 — Android Studio Kurmadan Bulutta APK Üretme (GitHub Actions)
Bilgisayarınıza hiçbir geliştirici aracı kurmadan doğrudan APK alabilirsiniz:
1. [github.com](https://github.com) üzerinde ücretsiz bir hesap açın ve **New repository** ile yeni bir depo oluşturun (ör. `honda-city-launcher`).
2. `HondaCityForXLauncher.zip` dosyasını açın ve içindeki **tüm dosya ve klasörleri** (`.github` klasörü dahil) GitHub deponuza yükleyin (**Add file > Upload files** veya GitHub Desktop).
3. GitHub deponuzun üst menüsünden **Actions** sekmesine tıklayın.
4. **Build Honda City APK** işinin yeşil tik (tamamlandı) olmasını bekleyin (yaklaşık 1-2 dakika sürer).
5. Tamamlanan işin içine girip alttaki **Artifacts** bölümünden **HondaCity-ForX-Launcher-APK** dosyasını indirin ve içindeki `app-debug.apk` dosyasını çıkarın.

## Yöntem 2 — Bilgisayarda Android Studio ile APK Üretme
1. **Android Studio** ile `HondaCityForXLauncher` klasörünü açın.
2. Üst menüden **Build > Build Bundle(s) / APK(s) > Build APK(s)** seçin.
3. APK dosyasını `app/build/outputs/apk/debug/app-debug.apk` yolundan alın.

## For-X Ekrana Kurulum ve Varsayılan Ana Ekran Yapma
1. `app-debug.apk` dosyasını bir **USB belleğe** atın (veya Google Drive / tarayıcı ile doğrudan For-X ekrana indirin).
2. For-X ekranda **Dosya Yöneticisi** üzerinden `app-debug.apk` dosyasına dokunup **Yükle** deyin (gerekirse *Bilinmeyen Kaynaklar* iznini açın).
3. **Ayarlar > Uygulamalar > Varsayılan Uygulamalar > Ana Ekran Uygulaması** menüsünden **Honda City Launcher** seçeneğini aktif edin.
4. Konum (GPS) izni sorulduğunda onay verin (canlı hız ve otomatik sürüş modu için gereklidir).
5. Karşılama adını değiştirmek için launcher içindeki **Ayarlar > Sürücü Adını Değiştir** menüsünü kullanabilirsiniz.
