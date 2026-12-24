# KALP

Telefonda çalan ya da mikrofondan gelen İngilizce havacılık telsizini telefonun içinde yazıya döken Android uygulaması (Android 10+, 64 bit).

**Yalnızca eğitim ve merak amaçlıdır. Metin hatalı olabilir, gerçek uçuşta kullanma.**

## APK'yı alma
1. Projeyi `main` dalına yükle. GitHub Actions derlemeyi kendisi başlatır.
2. İş bitince **Releases** sayfasından `KALP.apk` dosyasını telefona indir ve kur. İlk açılış için yaklaşık 1 GB boş alan gerekir.

## LiveATC ile kullanım
1. Uygulamada **Başlat**'a bas, ekran/ses yakalama iznini ver. Görüntü kaydedilmez, yalnızca ses işlenir.
2. LiveATC'yi tarayıcıda aç ve yayını çal.
3. Ses gelmiyorsa **Mikrofondan dinle**'yi aç ve yayını hoparlörden ver.

Uygulama LiveATC'ye kendisi bağlanmaz. LiveATC yayınların üçüncü taraf uygulamalarda kullanımına izin vermiyor; adres gömme ya da yayını/kayıtları dağıtma.

## Meydan ve çağrı adı çubuğu
- **Meydan**: San Francisco (KSFO) ya da New York Kennedy (KJFK) seçilirse o meydanın istasyon adları ve çevredeki uçaklar düzeltmede kullanılır.
- **Alttaki çubuk**: bir çağrı adı seçilirse yalnızca onunla ilgili konuşmalar görünür. **Hepsi** seçiliyken her şey görünür.

## İnternet kullanımı
Ses ve yazı telefondan çıkmaz. Meydan seçiliyken, canlı uçak listesi için adsb.lol'a yalnızca meydanın konumu sorulur. Ayarlar'dan kapatılabilir.

## ATC / PİLOT ayrımı ve düzeltme
- Konuşan, telsiz usullerinden (kim önce söylenir, geri okuma, pilota özgü kalıplar) ve etiketli kayıtlardan öğrenilen ağırlıklarla tahmin edilir. `?` = emin değil.
- Standart kalıplarda tek kelimesi bozuk yazılmış yerler düzeltilir ve `*` ile işaretlenir. Yön, tırman/alçal gibi kelimelere dokunulmaz. Çağrı adı yalnızca canlı listede tek ve açık bir eşi varsa düzeltilir.

## Kullanılanlar
- `app/src/main/assets/agirlik.txt`: UWB-ATCC derlemesinden (Jzuluaga/uwb_atcc, CC BY-NC-SA 4.0) öğrenilmiştir, aynı lisansla; ticari kullanma
- Uçak listesi: adsb.lol (ODbL 1.0)
- sherpa-onnx (Apache-2.0)
- qenneth/parakeet-tdt-0.6b-v3-finetuned-for-ATC (MIT; temel model NVIDIA parakeet-tdt-0.6b-v3, CC BY 4.0; eğitim verisi jacktol/ATC-ASR-Dataset). İki model `karisim.py` ile karıştırılır

`app/kisisel.jks` kişisel kurulum için hazır imza anahtarıdır. Uygulamayı mağazada yayımlayacaksan kendi anahtarını üret.
