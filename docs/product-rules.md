# Aturan Produk

Halaman ini mengumpulkan aturan produk yang berlaku untuk setiap perubahan di aplikasi. Kebutuhan lengkap ada di [dokumen PRD](prd_and_roadmap/00_INDEX.md). Halaman ini hanya memuat aturan yang tidak boleh dilanggar oleh kontributor.

## AI berjalan di perangkat

Semua AI di aplikasi berjalan di perangkat pengguna. Tidak ada AI yang berjalan di server.

- Model emosi wajah dan model jenis sampah berbentuk berkas TFLite yang dibawa di dalam aplikasi. Deteksi wajah memakai ML Kit di perangkat. Bingkai kamera diproses di perangkat dan tidak dikirim ke server.
- Server hanya menerima hasilnya. Catatan mood berisi id siswa, nilai emosi, asal catatan (`AI_CAMERA` atau `MANUAL_INPUT`), skor keyakinan dan catatan guru. Klaim sampah berisi id siswa, jenis sampah dan skor keyakinan. Tidak ada foto di dalamnya.
- Jangan menambah fitur yang mengirim gambar atau data lain ke server agar dianalisis oleh model, dan jangan memanggil model yang dihosting pihak lain. Kalau sebuah fitur butuh model baru, model itu dibawa di dalam aplikasi.
- Foto yang dikirim untuk disimpan sebagai data, seperti foto profil dan media di chat, bukan inferensi. Foto itu dikirim lewat endpoint unggah, dan video chat lewat alamat unggah bertanda tangan. Aplikasi tidak meminta server menganalisis berkas itu dengan AI.
- Saat mengubah model, layar pemindai atau layar kamera, sebutkan aturan ini di komentar pull request dan jelaskan data apa yang dikirim ke server. Isi pull request sendiri tetap hanya daftar commit, seperti diminta [CONTRIBUTING.md](../CONTRIBUTING.md).

## Model pengganti

Model yang terpasang sekarang masih model pengganti, sehingga hasilnya bisa salah. Rinciannya ada di [MODEL_PLACEHOLDERS.md](MODEL_PLACEHOLDERS.md).

- Layar pemindai hanya boleh dibuka dengan model sungguhan. Model pengganti hanya boleh dipakai di build debug atau di build yang sengaja dibuat dengan `-Pkibooz.allowPlaceholderModels=true`. Aturannya ada di `ml/ModelGate.kt`.

## Nilai mood

Catatan mood memakai empat nilai, yaitu `SENANG`, `SEDIH`, `MARAH` dan `BINGUNG`. Wajah netral dikirim sebagai `SENANG`, sesuai keputusan produk yang dicatat di [MODEL_PLACEHOLDERS.md](MODEL_PLACEHOLDERS.md). Pemetaan dari label model ke empat nilai itu ada di berkas konfigurasi di `assets/`, bukan di kode.

## Peran dan akses

- Layar pilih peran menawarkan dua peran, yaitu Guru dan Wali murid. Siswa bukan peran yang masuk sendiri. Peran Admin ada di kode tetapi belum punya layar di aplikasi. Wali murid menambahkan dan mengelola profil anaknya.
- Layar untuk satu peran tidak boleh bisa dibuka oleh peran lain. Aturannya ada di `ui/auth/SessionAccess.kt` dan diuji di `SessionAccessTest`. Layar kelas yang dipakai bersama boleh dibuka kedua peran, yaitu `DetailKelasActivity`, `VideoPembelajaranActivity`, `PesertaKelasActivity`, `ForumDiskusiActivity` dan `LeaderboardActivity`. Layar lain yang tidak terdaftar terbuka untuk kedua peran, jadi layar baru atau layar yang dipindahkan harus ditambahkan ke sana.
- Pemindai mood adalah fitur Guru. Pemindai sampah dan klaim poin adalah fitur Wali murid.

## Poin sampah

Klaim poin sampah dibatasi per hari. Setelah sisa klaim berpoin penuh hari itu habis, klaim tetap diterima tetapi poinnya dikurangi. Aplikasi menampilkan hal itu kepada pengguna dan tidak menyembunyikannya.

## Privasi pesan

Aplikasi belum punya notifikasi dorong. Aturannya sudah ditetapkan di PRD (FR-9.8) untuk saat fitur itu dibangun. Notifikasi dorong hanya membawa id percakapan dan id pesan, tanpa teks pesan. Aplikasi mengambil pesannya dari API lalu menampilkannya sebagai notifikasi di perangkat. Jangan menambahkan teks pesan ke muatan notifikasi dorong.

## Laporan crash

Build rilis yang diberi DSN mengirim laporan crash, ANR dan kinerja ke Sentry. Build debug dan build uji tidak pernah mengirim apa pun. Laporan tidak memuat data akun, tangkapan layar, hierarki tampilan, atau isi permintaan. Setiap kejadian membawa versi aplikasi, lingkungan `production`, peran (guru atau wali), konteks perangkat seperti model dan versi Android, serta satu id instalasi acak. Sampel kinerja 5 persen. Pernyataan privasi dan formulir Data Safety di Play Store harus menyebut pengumpulan ini sebelum rilis pertama yang memakai DSN.

## Tampilan

- Layar yang dipindahkan ke Compose tampil dan berperilaku sama seperti layar XML lama. Perubahan tampilan dikerjakan di pull request tersendiri, seperti di [compose-guide.md](compose-guide.md).
- Aplikasi hanya punya tema terang.
