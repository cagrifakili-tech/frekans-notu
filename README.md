# KALP

Telefonda çalan ya da mikrofondan gelen İngilizce havacılık telsizini, internete göndermeden yazıya döken Android uygulaması (Android 10+, 64 bit).

**Yalnızca eğitim ve merak amaçlıdır. Metin hatalı olabilir, gerçek uçuşta kullanma.**

## APK'yı alma
1. Projeyi `main` dalına yükle. GitHub Actions derlemeyi kendisi başlatır.
2. İş bitince **Releases** sayfasından APK'yı telefona indir ve kur.
   - `hizli`: küçük model, önce bunu dene.
   - `hassas`: büyük model, güçlü telefon ister.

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
- whisper.cpp (MIT)
- san2003m/whisper-small-atc (Apache-2.0; eğitim verisi CC BY-NC-SA, ticari kullanma)
- jacktol/whisper-medium.en-fine-tuned-for-ATC (MIT)

`app/kisisel.jks` kişisel kurulum için hazır imza anahtarıdır. Uygulamayı mağazada yayımlayacaksan kendi anahtarını üret.
