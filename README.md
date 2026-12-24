# KALP

Telefonda çalan ya da mikrofondan gelen İngilizce havacılık telsizini, internete göndermeden yazıya döken Android uygulaması (Android 10+, 64 bit).

**Yalnızca eğitim ve merak amaçlıdır. Metin hatalı olabilir, gerçek uçuşta kullanma.**

## APK'yı alma
1. Projeyi `main` dalına yükle. GitHub Actions derlemeyi kendisi başlatır.
2. İş bitince **Releases** sayfasından `KALP.apk` dosyasını telefona indir ve kur. İlk açılış için yaklaşık 1 GB boş alan gerekir.

## LiveATC ile kullanım
1. Uygulamada **Başlat**'a bas, ekran/ses yakalama iznini ver. Görüntü kaydedilmez, yalnızca ses işlenir.
2. LiveATC'yi tarayıcıda aç ve yayını çal.
3. Ses gelmiyorsa **Mikrofondan dinle**'yi aç ve yayını hoparlörden ver.

Uygulama LiveATC'ye kendisi bağlanmaz. LiveATC yayınların üçüncü taraf uygulamalarda kullanımına izin vermiyor; adres gömme ya da yayını/kayıtları dağıtma.

## ATC / PİLOT ayrımı ve düzeltme
- Konuşan, telsiz usullerinden (kim önce söylenir, geri okuma, pilota özgü kalıplar) ve etiketli kayıtlardan öğrenilen ağırlıklarla tahmin edilir. `?` = emin değil.
- Standart kalıplarda tek kelimesi bozuk yazılmış yerler düzeltilir ve `*` ile işaretlenir. Sayı, çağrı adı, yön, tırman/alçal gibi kelimelere dokunulmaz.

## Kullanılanlar
- `app/src/main/assets/agirlik.txt`: UWB-ATCC derlemesinden (Jzuluaga/uwb_atcc, CC BY-NC-SA 4.0) öğrenilmiştir, aynı lisansla; ticari kullanma
- sherpa-onnx (Apache-2.0)
- qenneth/parakeet-tdt-0.6b-v3-finetuned-for-ATC (MIT; temel model NVIDIA parakeet-tdt-0.6b-v3, CC BY 4.0; eğitim verisi jacktol/ATC-ASR-Dataset)

`app/kisisel.jks` kişisel kurulum için hazır imza anahtarıdır. Uygulamayı mağazada yayımlayacaksan kendi anahtarını üret.
