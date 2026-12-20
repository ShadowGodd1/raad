# Somali (Af-Soomaali) Localization Glossary for Raad

**Purpose.** Terminology and phrasing reference for localizing Raad (journal, prayer tracking, tasks, habits, routines, goals, progress, backup, security, settings) into Standard Somali (*Af-Soomaali*). Research date: 20 December 2026.

**How to read this glossary**

- **Preferred** = recommended translation for this app.
- **Attested** = the exact form is used in one of the fetched sources; source code is given.
- **Needs review** = no exact app-context attestation was found. The form is built from verified Somali roots/grammar and is the best available recommendation, but a native Somali reviewer (and, for fiqh terms, a knowledgeable religious reviewer) must approve it before release.
- Sources are cited as `[S#]`; full URLs are in section 1.
- The app should use **one spelling per term** everywhere. Variants are listed only to explain conflicts and to help reviewers.

---

## 1. Methodology and sources

**Method.** I prioritized (1) official Somali localization style guidance, (2) monolingual and bilingual Somali dictionaries, (3) an official Somali cybersecurity terminology book, (4) real Somali-language app/product usage, and (5) Somali prayer-time/fiqh usage. English-to-Somali candidates were checked back against Somali-to-English dictionary senses where possible. Conflicting recommendations are recorded in section 5 rather than silently merged. App-specific terms with no established equivalent are explicitly marked **needs review**.

**Sources actually fetched and used**

| Code | Source | Used for |
|---|---|---|
| S1 | [Microsoft Somali Localization Style Guide (PDF, “Top Tips for Microsoft Translation into Somali”)](https://download.microsoft.com/download/fcfc6c16-87ce-4226-a728-821c5ac400bc/som-SOM-StyleGuide.pdf) | Voice/tone, formal *adiga*, abbreviations, acronyms, capitalization, punctuation, UI-item quotation, `&` → `iyo`, gender-neutral wording, `dooro` not `guji`, `erayga sirta ah`, `xog dheeraad ah`, `ku noqon`, `isticmaale`. |
| S2 | [Qaamuus Dugsiyeedka Af Soomaaliga (Cabdalla Cumar Mansuur & Annarita Puglielli, 2022; PDF)](https://arcadia.sba.uniroma3.it/bitstream/2307/40902/1/qaamuus%20dugsiyeedka.pdf) | Monolingual dictionary meanings, word class, and singular/plural forms: *kaydi, jooji, raadi, dooro, xusuusqor, qabyo, hadaf, tallaabo, jadwal, hakad, quful, fure, celi, dhoofi, geli, xog, qayb, nooc, summad, xiriiriye, lifaaq, maanso, gabay, waqti, saacad, daqiiqad, ilbiriqsi, subax, galab, fiid, habeen, berri, shalay, hawl, mashruuc, mudan, sare, degdeg, fariiso, shaandhee, habee, kooxee, dheji*. |
| S3 | [R. David Zorc, Somali–English Dictionary, revised 2019 (PDF)](https://zorc.net/RDZorc/SOMALI/SOMALI-ENGLISH%3DDICTIONARY.pdf) | Somali → English sense checks and extra headwords: *khalad, digniin, ogeysiis, nuqul, tirtir, xusuusqor, qabyo, asturnaan/asturan, qarsoodi, jajab, niyad, gaar, horumar, maalmeed, toddobaadle, jadwal, quful, fure, celi, dhoofi, geli, gelin* (importing), *fariiso*. |
| S4 | [University of Kansas, Kansas African Studies Center, English–Somali Dictionary (Live)](https://kasc.ku.edu/english-somali-dictionary-live) | Numbers 0–20, 30, 40, 50, 100+, days, months, time words, basic words (`haa`, `maya`, `maanta`, `shalay`, `subax`, `galab`, `fiid`, `habeen`, `waa yahay`, `taariikh`, `saac`, `daqiiqa`, etc.). |
| S5 | [Hay’adda Isgaarsiinta Qaranka (NCA) / AGA / Akademiyadda Cilmiga, Dhaqanka iyo Suugaanta, *Taxanaha Ereybixinta Teknoolajiyadda, Qaybta 1aad: Amniga Saybarka* (September 2026; PDF)](https://nca.gov.so/uploads/documents/regulations/cybersecurity-terminology.pdf) | Official Somali cybersecurity terms and terminology methodology: *Furasireed, Furasireed marle, Sugid, Digniin, Baaqxir, Xogxir, Qoraalmuuqda, Xogjabin, Dhibside, Shabakad-ilaaliye, Iintire, Diiwaanmaarayn, Xogxir, Kalasoocxogeed, Diiwaanmaarayn, Idanxakamayn*, etc. Introduction (pp. 11–12) advises against literal translation and gives priority to existing Somali, then Arabic loans, then English. |
| S6 | [Mohamed Azhari, *Somali AI and tech glossary* (aggregates WordPress Somali glossary, Somali Digital Rights Lexicon, San Diego County Somali, AGA & NCA)](https://azhari.so/glossary/) | Index of modern tech usage, checked against the cited upstream sources where possible: `Settings=Dejinta`, `Home=Hoy`, `Delete=Tirtir`, `Archive=Arkiifiyaha`, `Cancel=Laal`, `Copy=Kareeb`, `Edit=Tifaftir`, `Remove=Bixi`, `Template=Moodal`, `Tag=Summad`, `Title=Cinwaan`, `Attachment=Lifaaq`, `Calendar=Kalandar`, `Optional=Dookh`, `Error=Qalad`, `Screenshot=Sawirshaashad`, `Plaintext=Qoraalmuuqda`, `Restore=Soo celi`, `Backup / restore=Kaydinta / soo celinta`, `Authentication=Sugid`, `Password=Furo-sireed`, `Data Encryption=Xogxir`, `Encryption=Gamaamud`, `Alert=Digniin`. Treated as an **aggregator**, not as an authority. |
| S7 | [Jaantus et al., *Buugyaraha Ereybixinta Xuquuqda Dhijitaalka ee Af Soomaaliga* (2023; PDF)](https://assets.jaantus.org/somali_digital_rights_lexicon_final.pdf) | Digital-rights concepts: `Gaaryeelidda Xogta` (data privacy), `Ilaalinta Xogta` (data protection), `Gamaamud` (encryption), `Gees ka Gees Gamaamudan` (end-to-end encrypted), `Xogdhig` (database), `Amniga Qadka` (cybersecurity), `Xuuraan` (surveillance), `Xogsawir` (data visualisation). |
| S8 | [Qaamuus.net, “Modern Somali Technology Dictionary: 38 Essential Digital Terms”](https://qaamuus.net/modern-somali-technology-dictionary) | Usage evidence for tech phrasing (secondary, explicitly not a standard): `Nuqul kayd ah` (backup), `Kaydi qoraalka`, `Nuqul ka samee qoraalka`, `Tirtir faylka`, `Furaha sirta ah`, `Lambar sir ah (PIN)`, `Xogta gaarka ah`, `Xiriiriye` (hyperlink), `Soo deji` (download), `Soo geli` (upload), `Fayl`, `Galka faylasha`. |
| S9 | [Qoraal.com Somali pages: Features](https://qoraal.com/so/features), [About](https://qoraal.com/so/about), [Somali dates and times](https://qoraal.com/so/guides/somali-dates-and-times), [Daily planner](https://qoraal.com/so/daily-planner), [To-do list](https://qoraal.com/so/whatsapp-to-do-list) | Real Somali-language notes/tasks app usage: `qoraallo` (notes), `hawlo` (tasks), `xasuusin` (reminder), `summado` (tags), `kayd` / `kayd gaar ah` (archive/separate storage), `qashin` (trash), `lifaaqyo` (attachments), `tallaabooyin` (steps), `soo noqnoqosho` (recurrence), `maalinle / toddobaadle / bille` (daily/weekly/monthly), `maanta / beri / caawa / subaxnimo / habeenimo`, `Asturnaanta` (privacy), `Maamul liiska hawlahaaga` (manage your task list), `Dib u soo celi` (restore), `nuqul ka samee` (make a copy). |
| S10 | [StaffKhata Somali user manual (Somali guide pages)](https://staffkhata.com/guide/so/company-setup) (also `/employees`, `/leave-and-holidays`, `/daily-attendance`, `/faq`, `/whatsapp-and-integrations`) | Natural app verbs/labels: `Kaydi isbeddellada` (Save changes), `Jooji` (Cancel), `Ku dar` (Add), `Dooro` (Select), `Raadi` / `ku raadi` (Search), `Wax ka beddel` (Edit), `Xaqiiji` (Confirm), `Hubi` (Verify/check), `Dejinta` (Settings), `Daar` / `Dami` (turn on/off), `Daaran` / `Dansan` (on/off state), `soo daahay` (late), `warbixinnada toddobaadlaha, billaha iyo sannadlaha ah` (weekly/monthly/yearly reports), `ku shaandhee` (filter), `wax ka beddel` (edit). |
| S11 | [AzanMap Somali, “Waqtiga salaadda Muqdisho”](https://azanmap.com/so/somalia/mogadishu/) | Prayer names and timetable terms: `Subax, Duhur, Casar, Maqrib, Cisha, Qorrax soo bax`, `Jadwalka salaadda`, `Dejinta xisaabinta`, `Habka xisaabinta`, `Qiblada`, `Masaajidda`, `Taariikhda Hijriga`, `Salaadda Jimcaha`, `Waqtiga salaadda`, `Adaan` (`adaanka maqrib`), `Goobta` (`Tilmaamaha goobta`). |
| S12 | [Wajibad, “Salaadaha Sunnooyinka (al-Nawaafil) Ama (Raatibka) Loo Yaqaana”](https://wajibad.wordpress.com/2016/01/09/salaadaha-sunnooyinka-al-nawaafil-ama-raatibka-loo-yaqaana); [SomaliTalk, “Salaadda”](https://somalitalk.com/salaat/salaad.html) | Islamic terms: `salaadaha sunnaha ah`, `sunnooyin`, `salaadaha waajibka ah`, `rakcadood`, `qiblad`, `adanka` (adhan), `aqiim` (iqamah), `cibaado`. |
| S13 | [*Kutubka dahaarada iyo salaadda* (1987 Somali fiqh booklet; PDF)](https://arcadia.sba.uniroma3.it/bitstream/2307/4384/1/Kutubka%20dahaarada%20iyo%20salaadda.pdf) | Fiqh usage: `salaadaha waajibka ah / faradka ah`, `rakcadood`, `gaabinta salaadda` (qasr; shortening on travel), `kulmiyo salaadda duhur iyo tan casar` (combining Dhuhr and Asr), `khudbadda Jimcaha`, `salaadda Jimcaha`. |
| S14 | [Somali Language Standard, SLS-0005 *Capitalization Standard* (Proposed draft, not official)](https://github.com/somastllc/somali-language-standard/blob/main/spec/orthography/0003-capitalization.md) | Only for the standard digraph rule: capitalize `Sh, Dh, Kh` with one capital letter, never `SH, DH, KH` in ordinary text. |
| S15 | [Omniglot, “Numbers in Somali”](https://www.omniglot.com/language/numbers/somali.htm) | Ordinal forms (`kowaad`, `labaad`, … `boqolaad`) and number-list cross-check. |

**General references not fetched as separate pages:** Standard Somali orthography/naxwe (1972 Latin script) and general knowledge of Somali grammar are used only for basic grammar statements in section 4. They are not presented as source-attested terminology below.

---

## 2. Terminology tables

### 2.1 Navigation and UI

| English | Somali (recommended) | POS / context | Evidence / notes |
|---|---|---|---|
| Home | **Hoy** (tab); **Bogga Hore** (screen title) | noun; nav label | `Hoy` = WordPress Somali glossary [S6]. `Bogga Hore` is the usual Somali web phrase for “home page”; tab use of `Hoy` **needs review** in an Android bottom bar. |
| Journal | **Xusuusqor** | noun (m.; pl. `xusuusqorro`, `xusuusqorrad`); section title | Dictionary: `xusuusqor` = diary, “book in which things one does not want to forget are written” [S2][S3]. Preferred over `Diiwaan` (register/ledger) and `Qoraal` (note/text). |
| Spiritual | **Cibaado** | noun; section title | `cibaado` = worship/devotion [S12]. This module is prayer-centred, so `Cibaado` is more natural than a literal adjective. Literal “spiritual” = `ruuxi`; **needs review** as a tab label. |
| Tasks | **Hawlaha** | noun pl.; section title | `hawl` = task/duty/work; pl. `hawlaha` [S2][S3]; Qoraal uses `hawlaha` for tasks [S9]. |
| Progress | **Horumar** | noun; section title | `horumar` = development, progress, advancement [S2][S3]. |
| More | **Dheeraad** / **Wax dheeraad ah** | noun/adj; nav/menu | Built on `dheeraad`/`xog dheeraad ah` (“more/further information”) [S1]. Short label `Dheeraad` **needs review**; `Wax dheeraad ah` is safer/clearer. |
| Search | **Raadi** (button/placeholder); **Raadin** (title/noun) | verb imperative / verbal noun | `raadi` = search for, look for [S2][S3]; `Raadin` = search [S9]; `ku raadi` [S10]. |
| Settings | **Dejinta** | noun (f. definite); title | `Dejinta` = Settings [S6][S10]. `Habaynta` = configuration/setup (use for a setup wizard, not the main Settings screen). |
| Back | **Dib** / **Ku noqo** | adverb / verb phrase; nav button | `noqo` = return [S2]; `ku noqon` = return to [S1]. `Dib` is the short conventional back label; exact top-bar label **needs review**. |
| Save | **Kaydi** | verb imperative | `kaydi` = store, reserve, preserve [S2][S3]; `Kaydi isbeddellada` = Save changes [S10]; `Kaydi qoraalka` [S8]. |
| Cancel | **Jooji** | verb imperative | `jooji` = halt, bring to a stop, prevent [S2][S3]; `Jooji wicitaanka` = Cancel call [S10]. Do **not** use `Tirtir` (delete) or `Baabi'i` (destroy/wipe) for Cancel. See 5.1 for `Laal`. |
| Done | **Dhammee** (action button); **La dhammeeyay** / **Dhammaaday** (status) | verb imperative / participle | `dhammee` = finish, complete [S2]; Qoraal uses `dhamee` and `dhammaaday` [S9] (spelling variant). Use `Dhammee` as the button, `La dhammeeyay` for “Done” status. |
| Close | **Xir** | verb imperative | `xir` = close/shut [S2][S3]. Also “tie/wear”, so keep context clear (e.g. `Xir fariinta`). |
| Add | **Ku dar** | verb phrase; imperative | `Ku dar` = Add [S9][S10]; built on `dar`/`geli` [S2]. |
| Edit | **Wax ka beddel** | verb phrase; imperative | Attested app usage: `wax ka beddel` (edit) [S10], `wax ka beddeshay` (edited) [S9]. Alternative `Tafatir` (WordPress glossary [S6]); `Beddel` = change/replace. See 5.3. |
| Delete | **Tirtir** | verb imperative | `tirtir` = erase, cross out, remove [S3]; `Tirtir faylka` [S8]; `Tirtir` [S6]. |
| Remove | **Ka saar** | verb phrase; imperative | `saar` = put/remove; `ka saar` = take out/remove. Preferred over WordPress `Bixi` [S6] (which also means pay/emit). Mark **needs review** if used as a destructive action label; `Ka saar` is transparent and recommended. |
| Restore | **Soo celi** / **Dib u soo celi** | verb phrase; imperative | `celi` = return, give back, restore [S2][S3]; `Restore = Soo celi` [S6]; `Dib u soo celi` = restore (from trash/backup) [S9]. |
| Undo | **Ka noqo** | verb phrase; imperative | Literally “withdraw/revert from”; **needs review** as a UI term. Keep separate from `Soo celi` (restore). |
| Redo | **Ku celi** | verb phrase; imperative | Dictionary: `ku celi` = do a previous action again, repeat [S2]; **needs review** as a UI term. |
| Next | **Xiga** | adj/adv; button | `cutubka xiga` = the next chapter [S10]. Good. |
| Previous | **Hore** / **Kii hore** | adj/adv; button | `hore` = previous/earlier [S3]; `Previous/Next` pair **needs review**. Use `Hore` (or `Kii hore`) consistently with `Xiga`. |
| Today | **Maanta** | adv/noun | [S4][S3][S9]. |
| Tomorrow | **Berri** | adv/noun | [S2][S4]; Qoraal accepts `beri / berri` [S9]. Use `Berri` (double r). |
| Yesterday | **Shalay** | adv/noun | [S2][S4]. |
| Copy | **Nuqul ka samee** (action); **Nuqul** (noun) | verb phrase / noun | `nuqul` = copy [S2][S3]; `nuqul ka samee` = make a copy [S8][S9]. Avoid `Kareeb` (WordPress [S6], not transparent). `Koobi` is a common loan but was not attested in the fetched sources. |
| Share | **Wadaag** | verb imperative | `wadaag` = share [S2][S3]; `la wadaag` [S9]. |
| Export | **Dhoofi** | verb imperative | `dhoofi` = send abroad, export [S2][S3]. Tech-data sense (export a file) **needs review**; add object: `Dhoofi xogta` / `Dhoofi faylka`. |
| Import | **Soo geli** | verb phrase; imperative | `gelin` = inserting, putting in, importing [S3]; `soo geli` = bring in / upload [S8]. For data import, **needs review**; pair consistently with `Dhoofi`. |
| Print | **Daabac** | verb imperative | `daabac` = print, publish [S2][S3]; `daabac` [S10]. |
| Open | **Fur** | verb imperative | `fur` = open [S2][S3][S8]. |
| View all | **Eeg dhammaan** | verb phrase | `eeg` = look/view; `dhammaan` = all [S10]. Phrase **needs review**; alternative `Dhammaan eeg`. |
| Manage | **Maamul** | verb imperative | `Maamul liiska hawlahaaga` = manage your task list [S9]; `maamul` = manage/administration [S3]. |
| Create new | **Cusub samee** / **Samee mid cusub** | verb phrase | `samee` = make/do [S9]; `cusub` = new. Exact button wording **needs review**; for a noun-led button, use `Qoraal cusub` / `Hawl cusub`. |
| Got it | **Waan fahmay** | phrase | “I understood.” **Needs review** as an onboarding button; softer alternative: `Waa yahay`. |
| OK | **Waa yahay** | phrase | “All right/OK” [S4]. Use for acknowledgement; do not confuse with `Haa` (Yes). |
| Yes | **Haa** | particle | [S4][S3]. |
| No | **Maya** | particle | [S4][S3]. |
| On | **Daar** (turn on); **Daaran** (state) | verb / adj | `Daar` = enable/turn on; `daaran tahay` = is on [S10]. |
| Off | **Dami** (turn off); **Dansan** (state) | verb / adj | `Dami` = turn off; `dansan tahay` = is off [S10]. |
| Enabled | **La daaray** / **Daaran** | participle / adj | Built from `Daar` [S10]; exact label **needs review**. |
| Disabled | **La damiyay** / **Dansan** | participle / adj | Built from `Dami` [S10]; exact label **needs review**. |
| Optional | **Ikhtiyaari** | adj | Standard Somali/Arabic loan; compare `Dookh` (WordPress [S6], obscure). **Needs review** in fetched dictionaries. |
| Required | **Waajib** / **Looga baahan yahay** | adj / phrase | `waajib` = obligatory, required [S12][S13]; for a form field `Waajib` is concise. Exact UI use **needs review**. |
| Loading… | **Waa la soo rarayaa…** / **Soo raraya…** | status phrase | **Needs review.** Based on `soo rar` (load); not attested in the fetched app sources. |
| Saving… | **Waa la kaydinayaa…** / **Kaydinaya…** | status phrase | **Needs review.** Based on `kaydi` [S2][S3]. |
| Saved | **La kaydiyay** / **Kaydsan** | participle/adj | `kaydsan` = stored/saved [S2]; `La kaydiyay` = was saved. Exact status label **needs review**. |
| Error | **Khalad** | noun (m.; pl. `khaladaad`) | `khalad` = error, mistake, fault [S3]. WordPress uses `Qalad` [S6]; choose one spelling and keep it consistent. |
| Warning | **Digniin** | noun (f.; pl. `digniimo`) | `digniin` = warning, alert, alarm [S2][S3][S5]. |
| Success | **Guul** (label); **Waad ku guuleysatay** (message) | noun / phrase | `guul` = success, victory [S2][S3]; `Guulaystay` = succeeded [S10]. Full message **needs review**; `Guul` is safe as a status heading. |
| Info | **Macluumaad** / **Ogeysiis** | noun | `ogeysiis` = notice, information [S3]; `macluumaad` is the common word for information. Use `Macluumaad` for an info panel, `Ogeysiis` for a notice/notification. |
| Retry | **Isku day mar kale** | phrase | “Try again.” **Needs review**; alternative `Dib u tijaabi` (re-test) is less natural for a generic retry. |
| Dismiss | **Xir** / **Iska dhaaf** | verb | `Xir` = close/dismiss [S2]; `Iska dhaaf` = ignore/overlook. Exact action **needs review**; use `Xir` for banners/snackbars. |
| Skip | **Ka bood** | verb phrase | `bood` = jump; `ka bood` = jump over/skip. **Needs review** as UI term. |
| Continue | **Sii wad** | verb phrase | `hoos u sii wad` = continue downward [S10]; `sii wad` = carry on. |
| Start | **Bilow** | verb imperative | `bilow` = begin, start [S2][S3][S10]. |
| Finish | **Dhammee** | verb imperative | [S2]; variant `Dhamee` [S9]. Use `Dhammee`. |
| Pause | **Hakad** (button); **Haki** (verb) | noun/verb | `hakad` = pause, pausing [S2][S3]; `haki` = pause/halt for a moment [S3]. Good contrast with `Jooji` (stop/cancel). |
| Resume | **Sii wad** | verb phrase | Same wording as Continue. If Pause/Resume must be visually distinct from Continue, use `Dib u bilow` (restart) for restart, not resume. Exact label **needs review**. |

### 2.2 Time, dates, and calendar

| English | Somali (recommended) | POS / context | Evidence / notes |
|---|---|---|---|
| Date | **Taariikh** | noun (f.; `taariikhda`) | [S4][S2][S10]. |
| Day | **Maalin** | noun (f.; `maalinta`) | [S4][S3][S2]. |
| Week | **Toddobaad** | noun (m.; `toddobaadka`) | [S4][S2][S3]. `Usbuuc` is an accepted Arabic loan; prefer `Toddobaad`. |
| Month | **Bil** | noun (f.; `bisha`) | [S4][S2]. |
| Year | **Sanad** / **Sannad** | noun (m.; `sanadka`/`sannadka`) | [S4][S2]; Qoraal uses `sannad` [S9]. Choose `Sanad` (single n) and keep it consistent, or `Sannadle` for the adjective as in [S9]/[S10]. |
| Daily | **Maalinle** (adj.) / **Maalmeed** | adj | `hawl maalinle ah` = daily task [S9]; `maalmeed` = daily [S3]. |
| Weekly | **Toddobaadle** | adj | `hawl toddobaadle ah` [S9]; `toddobaadlaha ah` [S10]; `toddobaadle` = weekly [S2][S3]. |
| Monthly | **Bille** | adj | `hawl bille ah` [S9]; `bilaha` (monthly reports) [S10]. |
| Yearly | **Sanadle** / **Sannadle** | adj | `sannadlaha ah` = yearly [S10]. Use one spelling. |
| Time | **Waqti** | noun (m.; `waqtiga`) | [S2][S4]; `wakhti` is an accepted spelling variant [S2]. Use `Waqti` for consistency with `Waqtiga salaadda`. |
| Hour | **Saacad** | noun (f.; `saacadda`) | [S2][S4]; `saac` poetic/short form [S2]. |
| Minute | **Daqiiqad** | noun (f.; `daqiiqadda`) | [S2][S4][S9]; KU spells `daqiiqa`; use `Daqiiqad` (standard). |
| Second | **Ilbiriqsi** | noun (m.; pl. `ilbiriqsiyo`) | [S2][S4]. |
| Reminder | **Xusuusin** (variant **Xasuusin**) | noun (verbal noun); feature | Dictionary base `xusuusi` → `xusuusin` [S2]; modern app Qoraal uses `xasuusin` throughout [S9]. Both are widely understood; choose **Xusuusin** to match the dictionary, or **Xasuusin** to match Qoraal. Do not mix. |
| Alarm | **Digniin** / **Saacadda digniinta** | noun / phrase | `digniin` = warning, alert, alarm [S2][S3]. If you need to distinguish from “warning”, use `Saacadda digniinta` (alarm clock) or the loan `Alaarm` [needs review]. |
| Morning | **Subax** | noun (m.) | [S4][S3][S9] (`subaxnimo` = in the morning). |
| Evening | **Fiid** | noun (m.) | `fiid` = evening, the time between Maghrib and Isha [S2][S4]; `galab` = afternoon. Qoraal uses `fiid`/`caawa` for evening/tonight [S9]. |
| Night | **Habeen** | noun (m.; pl. `habeeno`) | [S4][S3][S9] (`habeenimo` = at night). |
| Afternoon (extra) | **Galab** | noun (f.) | [S2][S4][S9] (`galabnimo`). |

**Days of the week** — recommended forms (Monday–Sunday) are the common education/media forms [S4][S9]:

| English | Somali | Notes |
|---|---|---|
| Monday | **Isniin** | Variant `Isniiin` not recommended; keep `Isniin`. |
| Tuesday | **Talaado** | Variants `Talaada`, `Salaasa` [S4]; use `Talaado`. |
| Wednesday | **Arbaco** | Variants `Arbaca` [S4]; use `Arbaco`. |
| Thursday | **Khamiis** | KU spelling `Khamiss`; standard `Khamiis`. |
| Friday | **Jimce** | Variants `Jimco`; use `Jimce`. |
| Saturday | **Sabti** | — |
| Sunday | **Axad** | — |

*Calendar order:* Somali dictionaries/primers sometimes list the week Saturday-first (`Sabti … Jimce`) and modern apps list Monday-first or Sunday-first. Follow the device locale/user setting; do not hard-code “week starts Monday” as a linguistic rule.

**Months (January–December)** — recommended set with common variants. Standard Somali has accepted month names; there is no single universal spelling set, so pick these and keep them consistent [S11][S4][S9]:

| English | Somali (recommended) | Common variants seen |
|---|---|---|
| January | **Janaayo** | `Jannaayo` [S4][S11] |
| February | **Febraayo** | — |
| March | **Maarso** | — |
| April | **Abriil** | — |
| May | **Maajo** | `May` [S11] |
| June | **Juun** | — |
| July | **Luuliyo** | `Luulyo` [S4] |
| August | **Agoosto** | `Ogosto` [S11] |
| September | **Sebteembar** | `Sebtembar` [S4] |
| October | **Oktoobar** | — |
| November | **Nofeembar** | `Noofembar` [S4] |
| December | **Diseembar** | `Disembar` [S4] |

### 2.3 Journal

| English | Somali (recommended) | POS / context | Evidence / notes |
|---|---|---|---|
| Journal | **Xusuusqor** | noun; screen title | [S2][S3] “diary”. |
| Entry | **Qoraal** (xusuusqor) | noun (m.; pl. `qoraallo`) | `qoraal` = writing/text/note [S2][S9]. For an app with both “Journal” and “Notes”, `Qoraal xusuusqor` is unambiguous; **needs review** as a UI label. |
| Entries | **Qoraallada** | noun pl. definite | `qoraallo` [S9] + definite plural `-da`. |
| Fragment | **Qoraal gaaban** | noun phrase | “Short note.” **Needs review**; chosen because `jajab` [S2][S3] means fragment/piece/broken part and sounds like something broken, not a quick note. |
| Draft | **Qabyo** / **Qoraal qabyo ah** | noun/adj | `qabyo` = incompleteness; `qabyo ah` = incomplete [S2][S3]. Good. |
| Template | **Qaab** | noun (m.; pl. `qaabab`) | `qaab` = form, pattern, format [S2]; StaffKhata uses `qaababka farriimaha` for message templates [S10]. Alternative `Moodal` [S6] is less general. |
| Writing prompt | **Weydiin qoraal** | noun phrase | Literally “writing question/prompt.” **Needs review**; recommended over a literal “prompt” coinage. |
| Collection | **Ururin** | noun (f.) | From `ururi` = gather, collect [S2]; `aruurin` = compilation/collection [S2][S3]. |
| Tag | **Summad** | noun (f.; pl. `summado`) | `summad` = mark, brand, symbol [S2][S3]; `summado` = tags [S9]; Tag = Summad [S6]. |
| Mood | **Niyadda** | noun (f. definite) | `niyad` = mind, thought, will, feeling [S2][S3]. **Needs review** as a “mood” selector label; alternative `Dareenka` (the feeling). |
| Private | **Qarsoodi** | adj/noun | `qarsoodi` = secrecy, secret, confidential [S2][S3]. Good for a private-journal badge. |
| Favourite | **La jecel yahay** | phrase/adjective | “Liked/beloved.” **Needs review**; alternative `Muhiim` (important/starred, used by Qoraal for tasks [S9]) or a star icon with `Xiddig`. |
| Pinned | **La dhejiyay** | participle | `dheji` = pin/fasten/stick [S2]. **Needs review** in the “pinned note” sense; alternative `La xidhay` (fixed) is less clear. |
| Archive | **Kayd gaar ah** (section); **U wareeji kaydka** (action) | noun phrase / verb phrase | Qoraal: `kayd gaar ahna dhig` = put in a separate archive; `Kayd iyo qashin` = Archive and trash [S9]. Preferred over WordPress `Arkiifiyaha` [S6]. |
| Trash | **Qashin** | noun (m.) | [S9][S6]; `qashinka u wareeji` = move to trash [S9]. |
| Versions / history | **Taariikhda noocyada** | noun phrase | `taariikh` = history [S2][S3]; `nooca 4.2` = Version 4.2 [S1]; `nooc` = version/type [S2]. **Needs review** as a screen title; `Noocyadii hore` = previous versions is an alternative. |
| Attachment | **Lifaaq** | noun (m.; pl. `lifaaqyo`) | `lifaaq` = enclosure/attachment [S2]; `lifaaqyo` [S9]; Attachment = Lifaaq [S6]. |
| Link | **Xiriiriye** | noun (m.; pl. `xiriiriyaal`) | `xiriiriye` = connector/link [S2]; `Xiriiriye` = hyperlink [S8]; Link = `Lingax`/`Linki` in WordPress [S6], but `Xiriiriye` is more Somali. |
| Word count | **Tirada erayada** | noun phrase | `tiro` = number/count [S2]; `eray` = word. **Needs review** as UI label. |
| Title | **Cinwaan** | noun (m.; pl. `cinwaanno`) | `cinwaan` = address/title [S3]; Title = Cinwaan [S6]. Good. |
| Body | **Qoraalka** | noun (m. definite) | “The text/writing” [S2]. **Needs review**; alternative `Nuxurka` (content/essence) [S3]. |
| Quote | **Xigasho** | noun (m.; pl. `xigashooyin`) | `xigasho` = copying/citation/quotation [S3]; `Xog xigasho` = citation [S6]. **Needs review** as a quote-block label; `Hadal xigasho ah` is a fuller phrase. |
| Poetry | **Maanso** (poetry); **Gabay** (a poem) | noun | `maanso` = poetry/verse; `gabay` = Somali poem [S2][S3]. Good. |

### 2.4 Spiritual / prayer tracking

| English | Somali (recommended) | POS / context | Evidence / notes |
|---|---|---|---|
| Prayer (Salah) | **Salaad** (salaadda) | noun (f.; pl. `salaado`) | [S12][S2][S11]. Prefer `salaad` for the formal act; `tukasho` = the act of praying (explanatory). |
| Obligatory prayers | **Salaadaha waajibka ah** / **Salaadaha faradka ah** | noun phrase | `salaadaha waajibka ah` [S12][S13]; `salaadaha faradka ah` [S13]. Recommend `Salaadaha waajibka ah` for general users. |
| Fajr | **Subax** / **Salaadda Subax** | noun / phrase | Somali prayer name `Subax` [S11][S13]; Arabic `Fajr` also understood. Use `Salaadda Subax` where `Subax` could be confused with “morning”. |
| Dhuhr | **Duhur** / **Salaadda Duhur** | noun / phrase | [S11]; also spelled `Duhur`/`Duhurka`; `Dhuhr` Arabic. |
| Asr | **Casar** / **Salaadda Casar** | noun / phrase | [S11]; Arabic `Asr`. Do not confuse with `casar` (afternoon) in time-only contexts. |
| Maghrib | **Maqrib** / **Salaadda Maqrib** | noun / phrase | [S11]; also `Maghrib` [S12]. Use `Maqrib` consistently. |
| Isha | **Cisha** / **Salaadda Cisha** | noun / phrase | [S11]; also `Cisho`/`Isha`. Use `Cisha` consistently. |
| Sunrise | **Qorrax soo bax** | noun phrase | [S11] `Qorrax soo bax`; literally “sun coming out”. Good. |
| Qada | **Qada** (salaadda qada) | noun; fiqh term | **Needs review.** Arabic-derived fiqh term (`Qadaa`) for making up a missed prayer; not attested in the fetched Somali sources. Explain in UI: `Salaadda qada (la soo celinayo)`. |
| Qasr | **Gaabinta salaadda** (Qasr) | noun phrase | Attested in 1987 Somali fiqh booklet: `Gaabinta Salaadda` for shortening prayer on travel [S13]. Arabic `Qasr` can be shown in parentheses. Good. |
| Jam' | **Kulmi** / **Isku dar** (salaadaha la kulmiyo) | verb/noun phrase | 1987 booklet: `uu kulmiyo salaadda duhur iyo tan casar` = combine Dhuhr and Asr [S13]. `Isku dar` = combine. Recommend `Kulmi (isku dar)` with a short explanation; **needs review** as a feature label. |
| Jumu'ah | **Salaadda Jimcaha** | noun phrase | [S11][S13]; `Jimce` = Friday. |
| Sunnah | **Sunnah** / **Sunno** (pl. `sunnooyin`) | noun | `salaadaha sunnaha ah`, `sunnooyin` [S12]; `Sunno` is the natural Somali form. |
| Voluntary prayer | **Salaadaha sunnaha ah** / **Salaadaha tabaruc ah** | noun phrase | `salaadaha sunnaha ah` (and `al-Nawaafil`/`Raatibka`) [S12]; `tabaruc` = voluntary. Recommend `Salaadaha sunnaha ah (tabaruc)` for clarity. |
| Rak'ah | **Rakcad** (pl. **rakcadood**) | noun (f.) | `rakcadood` [S12][S13]; also spelled `rakco` in some sources. Use `Rakcad` (pl. `rakcadood`). |
| Mosque | **Masjid** (pl. **Masaajid**) | noun | [S11] `Masaajidda`; `masjid` common Somali. |
| Qibla | **Qiblad** (qiblada) | noun (f.) | [S11][S12] `Qiblada`. |
| Hijri | **Hijri** / **Taariikhda Hijriga** | noun / phrase | [S11] `Taariikhda Hijriga`. Good. |
| Location | **Goobta** | noun (f. definite) | `goob` = place/location [S6]; AzanMap `Tilmaamaha goobta` [S11]. Good. |
| Calculation method | **Habka xisaabinta** | noun phrase | AzanMap `Dejinta xisaabinta`, `Hab` (method), `Sida waqtiyada loo xisaabiyo` [S11]. Good. |
| Timetable | **Jadwalka salaadda** | noun phrase | [S11] exact. |
| Window (prayer time window) | **Muddada waqtiga** / **Waqtiga la ogol yahay** | noun phrase | **Needs review.** There is no verified single UI term for a prayer “window”. Prefer showing the actual time range (`Subax: 04:41–05:55`) rather than a literal “window”. |
| On time | **Waqtigeeda** | adverb/noun phrase | **Needs review.** Literally “at its time”; recommended for “prayed within its time”. Alternative `Waqti ku jirta`. |
| Late | **Daahay** / **Daahsan** | adj/participle | `soo daahay` = late [S10]. Good. For a prayer status, `La daahay` or `Waqtigii ka dambeeyay` **needs review**. |
| Missed | **La seegay** | participle phrase | **Needs review.** `Seeg`/`la seegay` = missed; not attested in fetched sources. Alternative `Maqan` (absent) is attested in general usage [S10] but less precise. |
| Excused | **Cudursan** / **Xaalad gaar ah** | adj / phrase | **Needs review** and sensitive: what counts as an excuse (travel, illness, menstruation) is a fiqh judgment. Recommend neutral `Cudursan` (excused) / `Xaalad gaar ah` (special case) and have the fiqh rules reviewed locally. |
| Not applicable | **Lama khuseeyo** | phrase | **Needs review** as a status label. Literally “does not apply”; clear and polite. |
| Unrecorded | **Aan la diiwaangelin** | phrase | **Needs review** as a status label. Built from `diiwaangelin` = registration/recording [S10]. |
| Record | **Diiwaangeli** (verb); **Diiwaangelin** (noun) | verb / noun | `diiwaangelin`/`isdiiwaangelin` [S10]; `diiwaan` = record/register. Good. |
| Prayer time | **Waqtiga salaadda** | noun phrase | [S11] exact; also the question `Waqtiga salaadda waa goorma?` is natural Somali. |
| Adhan | **Adaan** (adanka) | noun (m.) | SomaliTalk `adanka` [S12]; AzanMap `adaanka maqrib` [S11]. Good. |
| Countdown | **Waqtiga ka hadhay** | noun phrase | “Time remaining.” **Needs review**; alternative `Tirada hoos u dhacda` (literal countdown) is less natural. |
| Quiet hours | **Saacadaha aamusnaanta** | noun phrase | **Needs review.** Literally “hours of silence”; not attested. Alternative `Saacadaha aan la dhibin` (do-not-disturb) is longer. |

### 2.5 Tasks, habits, routines, and goals

| English | Somali (recommended) | POS / context | Evidence / notes |
|---|---|---|---|
| Task | **Hawl** (pl. **Hawlaha**) | noun (f.; pl. `hawlo`) | [S2][S3] “work, task, duty”; `hawlaha` = tasks [S9]. |
| Project | **Mashruuc** | noun (m.; pl. `mashaariic`) | [S2][S3] project/plan. Good. |
| Inbox | **Sanduuqa soo gelaya** | noun phrase | **Needs review.** `sanduuq` = box [S2]; `soo gelaya` = incoming. For a concise label, `Sanduuqa` or loan `Inbox` may be clearer; test with users. |
| Due date | **Taariikhda dhammaadka** | noun phrase | **Needs review** as exact UI label. Qoraal uses `taariikh` (date) for due dates and `Kuwa taariikhda leh` (with a due date) [S9]. `Taariikhda dhammaadka` = final/deadline date is clearer for a form field. |
| Priority | **Mudnaanta** | noun (f. definite) | `mudan` = worth, merit; `mudnaan` = importance/priority [S2][S3]. Good. |
| Low | **Hoose** | adj | “Low/lower.” [general; `hoose` = lower]. Part of priority scale; **needs review** as a UI scale. |
| Normal | **Caadi** | adj/noun | `caadi` = normal, usual, ordinary [S2][S3]. Good. |
| High | **Sare** | adj | `sare` = high/upper [S2]. Good. |
| Urgent | **Degdeg** | adj/noun | `degdeg` = quick/urgent [S2][S3]. Good. |
| Subtask | **Hawl-hoosaad** | noun | **Needs review.** Constructed as “sub-task”; Qoraal expresses the concept as `hawl u kala qaybi qaybo yaryar` (split a task into small parts) and `tallaabooyin` (steps) [S9]. Consider `Tallaabo` if subtasks are checklist steps. |
| Recurrence / repeat | **Soo noqnoqosho** (noun); **Ku celi** (repeat action) | noun / verb phrase | `soo noqnoqosho` [S9] (`Hawlo soo noqnoqda` = recurring tasks; `Hawl soo noqnoqota`); `celi`/`ku celi` = repeat [S2]. Good. |
| Habit | **Caado** | noun (f.; pl. `caadooyin`) | `caado` = custom, habit, way [S2][S3]. Good. |
| Streak | **Joogte** (short label) / **Maalmaha isku xigta** (explanation) | noun / phrase | **Needs review.** No established UI term found. `Joogtayn` = continuity/maintenance; `joogte` is a concise derived label. `Maalmaha isku xigta` = consecutive days; safer if a phrase fits. |
| Target | **Bartilmaameed** | noun (m.; pl. `bartilmaameedyo`) | `bartilmaameed` = target/mark/reference point [S2]; `Bartilmaameed` = destination [S6]. Good. |
| Routine | **Jadwal** (pl. **Jadwalo**) | noun (m.) | `jadwal` = timetable, schedule, program, scheme [S2][S3]. For “daily routine”, `Jadwal maalmeed`. Good. |
| Step | **Tallaabo** (pl. **Tallaabooyin**) | noun (f.) | [S2]; `tallaabooyin` = steps [S9]. Good. |
| Goal | **Hadaf** (pl. **Hadafyo**) | noun (m.) | `hadaf` = aim, objective, goal [S2]. Good. (Zorc lists a homonym `hadaf` = failure/mistake [S3]; the 2022 dictionary sense “goal/aim” and common modern usage are intended.) |
| Milestone | **Tallaabo muhiim ah** | noun phrase | **Needs review.** Literally “important step”; no established single term found. For a timeline label, `Heer` (level/stage) is an alternative if context is clear. |
| Progress | **Horumar** | noun (m.) | [S2][S3]. Good. |
| Achieve / achieved | **Gaadho** (achieve) / **La gaadhay** (achieved) | verb / participle | **Needs review** as UI labels. `gaadho` = reach/attain; `la gaadhay` = attained/achieved. Alternative `Gaaray` (reached). |
| Pause (verb) | **Hakad** / **Haki** | noun / verb | [S2][S3]; see 2.1. |
| Retire (habit/goal) | **Ka fariiso** | verb phrase | `ka fariiso` = stop/withdraw from [S2]; `hawlgab` = retired (from work) [S2]. **Needs review** for retiring a habit/goal; alternative `U wareeji kaydka` (archive) if the record is kept. |
| Archive | **Kayd gaar ah** / **U wareeji kaydka** | noun phrase / verb phrase | [S9]; see 2.3. |
| Trash | **Qashin** | noun | [S9][S6]. |
| Calendar | **Kalandar** | noun (f./m. loan) | `Kalandar` [S6]; older Somali `maalintiris` (calendar) [not in S2/S3 headwords checked]. `Kalandar` is the practical modern label; **needs review** for gender/article (`kalandarka`). |
| Category | **Qayb** (pl. **Qaybo**) | noun (f.; pl. `qaybo`) | `qayb` = part, share, category [S2][S3]; `Qaybaha` = categories. Preferred over WordPress `Khaanado` [S6] (compartments/boxes). |
| Filter | **Shaandhee** (verb); **Shaandhayn** (noun) | verb / verbal noun | `shaandhee` = sift/filter/sort [S2]; `shaandhayn` = filtering [S6]; `ku shaandhee` [S10]. Good. |
| Sort | **Kala saar** / **Habee** | verb phrase | **Needs review** as a single UI label. `habee` = arrange, organize, put in order [S2][S3]; `kala saar` = separate/classify. For “Sort by date”, `Ku habee taariikhda` / `Kala saar taariikhda`; test both. |
| Group | **Koox** (noun); **Kooxee** (verb) | noun / verb | `koox` = group [S2]; `kooxee` = group into groups [S2]. Good. |

### 2.6 Progress

| English | Somali (recommended) | POS / context | Evidence / notes |
|---|---|---|---|
| Streak | **Joogte** / **Maalmaha isku xigta** | noun / phrase | **Needs review**; see 2.5. |
| Heatmap | **Khariidadda hawlaha** | noun phrase | **Needs review.** Literal `Khariidadda kulaylka` (heat map) is possible but less user-friendly. Recommended label describes it as an activity map; keep the literal in help text only if needed. |
| Activity | **Dhaqdhaqaaq** | noun (m.) | “Movement/activity.” **Needs review** for an activity log; alternative `Hawl` / `Hawlaha` (tasks/activities) [S9]. |
| Achievements | **Guulaha** | noun pl. definite | `guul` = victory, success, achievement [S2][S3]; `Guulaha` = achievements. Good. |
| Personal record | **Rikoorka gaarka ah** | noun phrase | **Needs review.** `gaar` = personal/private [S2]; `rikoor` is a common sports loan but not in fetched sources. Alternative `Natiijada ugu fiican` (best result). |
| Review | **Dib u eegis** | noun | Attested: `Dib u eegis` = review [S10]; `Dibu-eegis` [S6]. Good. |
| Weekly review | **Dib u eegista toddobaadka** | noun phrase | `dib u eegis` [S10] + `toddobaadka` (the week). Good. |
| Monthly review | **Dib u eegista bisha** | noun phrase | `bisha` = the month. Good. |
| Yearly review | **Dib u eegista sanadka** | noun phrase | `sanadka` = the year. Good. |
| Statistics | **Tirakoob** | noun (m.) | **Needs review** in fetched sources; standard Somali for statistics. Alternative `Istaatiikada` (WordPress stats [S6]) or `Xisaabaad` (accounts/statistics; used in AGA text [S5]). |
| Category statistics | **Tirakoobka qaybaha** | noun phrase | **Needs review**; `qaybaha` = the categories [S2]. |

### 2.7 Security and backup

| English | Somali (recommended) | POS / context | Evidence / notes |
|---|---|---|---|
| App lock | **Qufulka abka** | noun phrase | **Needs review** as a feature label. `quful` = lock [S2][S3]; `ab` = app (StaffKhata `abka` [S10]). For a more formal label, `Qufulka barnaamijka` (program/app lock). |
| Passcode | **Koodhka sirta ah** | noun phrase | **Needs review** as exact UI term. `koodh` = code (loan), `sir` = secret [S2][S3]. If the passcode is numeric, use `Lambar sir ah` (PIN). |
| PIN | **Lambar sir ah (PIN)** | noun phrase | [S8] exact; `Lambar sir ah · CPJ digital safety kit` [S6]. Good. |
| Biometric | **Aqoonsiga jirka** | noun phrase | **Needs review** as a generic biometric label. StaffKhata uses `aqoonsiga jirka` / `mashiin aqoonsiga jirka ah` for a biometric attendance device [S10]. If you want a more technical term, `aqoonsiga bayoolajiga` is possible but was not attested. |
| Fingerprint | **Sawirka faraha** | noun phrase | **Needs review.** `sawir` = image/print [S2][S3]; `far` = finger [S2]. Literally “picture of the fingers”; unambiguous and natural. |
| Recovery key | **Furaha soo celinta** | noun phrase | **Needs review.** `fure` = key [S2][S3]; `soo celin` = restore [S6][S9]. Recommended composition. |
| Backup | **Nuqul kayd ah** (noun); **Kaydi** (verb) | noun phrase / verb | `Nuqul kayd ah` = backup copy [S8]; `Kaydinta / soo celinta` = backup / restore [S6]; `kaydi` = store/save [S2][S3][S10]. For the feature title, `Kayd` or `Nuqul kayd ah`; for the action, `Kaydi` or `Samee nuqul kayd ah`. |
| Restore | **Soo celi** / **Dib u soo celi** | verb phrase | [S6][S9]; see 2.1. |
| Merge | **Isku dar** | verb phrase | **Needs review** as a backup-merge label. `isku dar` = combine/add together; `isku darka` = combination. Alternatives `Isku biir` (join) if merging one backup into another. |
| Replace | **Ku beddel** | verb phrase | `beddel` = change, exchange, replace; dictionary example `wax kale ku doorin` = replace with something else [S2][S3]. Good. |
| Encrypted | **Gamaamudan** | adj/participle | Attested pattern: `Gees ka gees gamaamudan` = end-to-end encrypted [S7]; root `Gamaamud` = encryption [S7]. NCA uses `Baaqxir` (encryption) and `Xogxir` (data encryption) [S5]; `Baaqxiran`/`Xogxiran` for “encrypted” would **need review**. For a badge, `Gamaamudan` is the best-evidenced form. |
| Password | **Erayga sirta ah** | noun phrase | Microsoft style guide uses `erayga sirta ah` [S1]. Also `Furaha sirta ah` [S8][S10] and official NCA `Furasireed` [S5][S6]. See 5.7. |
| Plaintext | **Qoraalmuuqda** | noun | Official NCA term: `Plaintext = Qoraalmuuqda` [S5]; contrast `Qoraal qarsoon` (cipher text) [S5]. Good. |
| Export | **Dhoofi** | verb | [S2][S3]; tech-data sense **needs review**; use `Dhoofi xogta` / `Dhoofi faylka`. |
| JSON | **JSON** (do not translate) | proper noun / format | Keep Latin `JSON`; e.g. `Faylka JSON`. Do not invent a Somali expansion unless one is officially supplied. |
| CSV | **CSV** (do not translate) | proper noun / format | Keep `CSV`; StaffKhata text uses `fayl CSV ah` [S10]. |
| Markdown | **Markdown** (do not translate) | proper noun / format | Keep `Markdown`; no Somali equivalent was verified. |
| Screenshot protection | **Ka-hortagga sawirshaashadda** | noun phrase | **Needs review.** `Sawirshaashad` = screenshot [S6]; `ka-hortag` = prevent/block. Alternative `Ilaalinta sawirshaashadda` (screenshot protection) if the feature is framed positively. |
| Privacy | **Asturnaan** | noun (f.) | Qoraal uses `Asturnaanta` = Privacy (footer) [S9]; Zorc: `asturnaan` = preservation/covering, `asturan` = preserved, covered, secret [S3]. For data-privacy/legal text, Jaantus uses `Gaaryeelidda xogta` [S7]. |
| Security | **Amniga** | noun (m. definite) | `amniga` = security [S5][S6][S11]; `amni` = security/safety [S2]. Good. |
| Diagnostics | **Baaritaan farsamo** | noun phrase | **Needs review.** `baaritaan` = investigation, inspection, analysis [S2][S3]; `farsamo` = technical. If the screen shows logs/device info, `Macluumaadka baaritaanka` (diagnostic information) may read better. |
| Wipe / delete all data | **Tirtir dhammaan xogta** | verb phrase | `tirtir` = erase/delete [S3]; `dhammaan` = all [S10]; `xog` = data [S7][S8]. The phrase is transparent and destructive; **needs review** only for whether “wipe” should use a stronger verb (`Baabi'i`, common Somali for destroy) and for confirmation copy. |
| Confirm | **Xaqiiji** | verb imperative | `xaqiiji` = make certain, verify, confirm [S2]; `Xaqiiji` [S10]. Good. |
| Authentication | **Sugid** | noun (verbal noun) | Official NCA/AGA term: `Authentication = Sugid` [S5][S6]; `Adeegsade sugid` = user authentication [S6]; `Habsugid badane` = multi-factor authentication [S5][S6]. Good. |

### 2.8 Common phrases and empty states

| English | Somali (recommended) | Context | Evidence / notes |
|---|---|---|---|
| Are you sure? | **Ma hubtaa?** | confirmation dialog | `hubi`/`hub` = be certain/verify [S2][S3]; `Ma hubtaa?` is the natural question. **Needs review** only for the exact gender/register; it is widely usable with `adiga`. |
| Choose one | **Mid dooro** | selection prompt | `dooro` = choose [S1][S2][S3]; `mid` = one (of them). Natural and concise. |
| No items yet | **Weli waxba ma jiraan** | empty list | **Needs review.** `weli` = yet; `waxba ma jiraan` = there are no things/nothing. Literally “yet there are no things”. |
| Nothing here yet | **Halkan weli waxba kama jiraan** | empty screen | **Needs review.** `halkan` = here; `kama jiraan` = are not in/here. Alternative shorter: `Waxba halkan kama jiraan`. |
| Search | **Raadi** | button/placeholder | [S1][S2][S3][S10]. |
| Type to search | **Qor si aad u raadiso** | search field helper | **Needs review.** `qor` = write/type; `si aad u raadiso` = so that you search. Natural; test length in small fields. |
| Show more | **Wax dheeraad ah muuji** | list expansion | **Needs review.** `xog dheeraad ah` = more/further information [S1]; `muuji` = show [S2][S6]. Alternative `Sii muuji` (show more). |
| Show less | **Wax yar muuji** | list collapse | **Needs review.** Literally “show a little”; alternative `Laab` (fold/collapse) or `Qari` (hide) [S2]. |
| Learn more | **Wax dheeraad ah baro** | help/about link | **Needs review.** `baro` = learn [S2][S3]; alternative `Faahfaahin dheeraad ah` (more details) if it opens an info page rather than a lesson. |
| OK | **Waa yahay** | dialog button | [S4]; see 2.1. |
| Yes / No | **Haa / Maya** | dialog buttons | [S4][S3]. |

### 2.9 Numbers 0–20, 30, 50, 100, and ordinals

Use Western digits (`0–9`) and Somali number words as needed; the app should normally show numerals. `1` before a noun is usually `hal` (e.g. `hal hawl` = one task); in counting it is `kow` [S15].

| Numeral | Somali | Numeral | Somali | Numeral | Somali |
|---|---|---|---|---|---|
| 0 | **eber** | 8 | **sideed** | 16 | **lix iyo toban** |
| 1 | **kow** (counting) / **hal** (with noun) | 9 | **sagaal** | 17 | **toddoba iyo toban** |
| 2 | **laba** | 10 | **toban** | 18 | **sideed iyo toban** |
| 3 | **saddex** | 11 | **kow iyo toban** | 19 | **sagaal iyo toban** |
| 4 | **afar** | 12 | **laba iyo toban** | 20 | **labaatan** |
| 5 | **shan** | 13 | **saddex iyo toban** | 30 | **soddon** |
| 6 | **lix** | 14 | **afar iyo toban** | 50 | **konton** |
| 7 | **toddoba** | 15 | **shan iyo toban** | 100 | **boqol** |

*Sources:* [S4] (KU lists `seddex` and `soddon`; normalized to standard `saddex`, `soddon` as in [S15]); [S3] also gives `soddomaad` etc. Keep `saddex` and `soddon` for consistency.

**Ordinals:** 1st `kowaad`, 2nd `labaad`, 3rd `saddexaad`, 4th `afaraad`, 5th `shanaad`, 6th `lixaad`, 7th `toddobaad`, 8th `siddeedaad`, 9th `sagaalaad`, 10th `tobnaad`, 20th `labaatanaad`, 30th `soddonaad`, 50th `kontonaad`, 100th `boqolaad` [S15]. Use `-aad` forms after a noun: `casharka 3aad` (the 3rd lesson), `bishii 2aad` (the 2nd month).

**Quantity phrasing examples:** `hal hawl` (one task), `laba hawlood` (two tasks), `saddex maalmood` (three days), `afar saacadood` (four hours), `shan daqiiqo` (five minutes), `toddobaad` (one week), `boqol` (100). Plural counting forms after numbers vary (`-ood`, `-o`); when in doubt, let the numeral stand alone or use a vetted phrase.

---

## 3. Grammar and orthography notes for UI translation

1. **Direction and script.** Somali is written left-to-right in the official Latin script. Do not apply Arabic-script fonts or RTL layout to Somali text. Arabic script may appear only in user content or quoted Quranic text. The official alphabet includes `c, dh, kh, q, x, sh`; digraphs are single letters.
2. **Capitalization.**
   - Capitalize the first word of a sentence/label and proper names.
   - Capitalize days and months (`Isniin`, `Janaayo`) [S1][S9].
   - For digraphs, capitalize only the first letter: `Sh`, `Dh`, `Kh` — not `SH`, `DH`, `KH` [S14].
   - Prefer **sentence case** for buttons/messages and titles (`Kaydi isbeddellada`, `Dejinta`, `Taariikhda noocyada`). Microsoft’s style guide permits English-style capitalization of UI items/headings [S1], but Somali prose normally does not capitalize every noun in a title; sentence case is safer and looks less translated. Product name `Raad` stays as-is.
3. **Punctuation.**
   - Use standard Latin punctuation: `.` `,` `?` `!` `:` `;` and parentheses. No inverted punctuation.
   - Use a period after abbreviations (`Xaraf → X.`) [S1]. Acronyms can stay in Latin capitals; plural acronyms take `-yo` [S1].
   - In running text, write `iyo` instead of `&` [S1]. Do not use `+` or `~` for screen-reader-critical text [S1].
   - Quotation marks: both straight and curly double quotes are acceptable; do **not** wrap UI labels in quotes when referring to them in instructions [S1].
   - Do not insert apostrophes into native Somali words (e.g. write `raadi`, `maanta`, `salaad`, not `raa'di`). An apostrophe may appear only in genuine foreign names/titles.
4. **Address and tone.**
   - Use the formal singular **`adiga`** (“you”) [S1], not slang or dialect forms.
   - Use short, direct sentences; avoid literal English word order [S1][S5].
   - Use generic verbs for touch/mouse: **`dooro`** (select) rather than `guji` (click/tap) in instructions [S1]; `Taabo` (tap) is natural in touch-only copy if you prefer it, but keep one convention.
   - Avoid gendered pronouns for generic users; use `qof`, `isticmaale`, `adiga`, or plural nouns [S1]. Role nouns (`isticmaale`, `shaqaale`, `macmiil`) are preferred over `isaga`/`iyada`.
5. **Buttons vs titles: verb vs noun.**
   - **Buttons/actions** use the singular imperative, which in Somali is the bare verb stem: `Kaydi` (Save), `Jooji` (Cancel), `Tirtir` (Delete), `Raadi` (Search), `Ku dar` (Add), `Dooro` (Select), `Fur` (Open), `Xir` (Close), `Soo celi` (Restore), `Dhammee` (Finish), `Bilow` (Start), `Sii wad` (Continue).
   - **Screen titles/sections** normally use a noun, often in the definite form: `Dejinta` (Settings), `Hawlaha` (Tasks), `Horumar` (Progress), `Xusuusqor` (Journal), `Amniga` (Security), `Asturnaan` (Privacy). Do not put an imperative verb on a section tab (avoid `Kaydi` as a tab title).
   - Do not stack polite particles (`fadlan`) on every button; reserve `Fadlan` for body instructions/requests.
6. **Gender, definite articles, and number.**
   - Somali nouns have grammatical gender and the definite article is a suffix: masculine usually `-ka/-ga` (`waqtiga`, `xusuusqorka`, `kaydka`, `kalandarka`), feminine usually `-ta/-da` (`salaadda`, `xogta`, `taariikhda`, `hawsha`, `qaybta`, `bisha`). The consonant and article change with the noun class, not by a simple rule; always copy the form from a dictionary or a native reviewer.
   - Short labels often drop the article (`Hawl cusub`, `Qoraal cusub`), while titles and running text often keep it (`Hawsha cusub` = the new task; `Qoraalka` = the text/body). Do not add `-ka` or `-ta` mechanically to a borrowed or plural noun.
   - Plurals are irregular. Common UI plurals: `hawl` → `hawlaha` (tasks), `qoraal` → `qoraallada` (entries/notes), `summad` → `summado` (tags), `qayb` → `qaybaha` (categories), `tallaabo` → `tallaabooyin` (steps), `lifaaq` → `lifaaqyo` (attachments), `nooc` → `noocyada` (versions), `guul` → `guulaha` (achievements), `masjid` → `masaajid` (mosques), `rakcad` → `rakcadood` (rak'ahs).
   - When a noun is modified by a number or a determiner, the noun’s ending may change (`laba hawlood`, `shan daqiiqo`). Do not compose these forms by hand in strings unless reviewed; store full plural/count forms or use numerals.
7. **Loanwords and Arabic/English/Italian influence.**
   - AGA/NCA methodology: prefer an existing Somali word; if none, a Somali compound; then Arabic loans; then English/international loans with Somali pronunciation; avoid literal translation [S5].
   - **Islamic terms are normally kept in their established Arabic-derived Somali forms**: `salaad`, `sunno`, `rakcad`, `qiblad`, `adaan`, `waajib`, `qada`, `qasr`, `jam`—with Somali spelling and Somali plural/inflection (`rakcadood`, `sunnooyin`). Do not replace them with English or with newly coined Somali words.
   - **Tech/international terms** commonly stay as loans where they are the accepted term: `PIN`, `JSON`, `CSV`, `Markdown`, `Wi-Fi`, `fayl` (file), `koodh` (code), `kalandar` (calendar), `app` → `ab`/`barnaamij`. Avoid over-translating proper nouns and file formats.
   - Do not invent a Somali expansion for an acronym (`JSON`, `CSV`, `PIN`) unless an official expansion is supplied; keep the acronym and explain its function in Somali if needed.
8. **Islamic usage and sensitivity.**
   - Use `salaad` for the prayer; `tukasho` is the act of praying and is fine in explanatory text, not as the name of the feature.
   - In prayer cards, write `Salaadda Subax`, `Salaadda Duhur`, `Salaadda Casar`, `Salaadda Maqrib`, `Salaadda Cisha` to avoid ambiguity (`Subax` alone also means morning; `Casar` alone also means afternoon).
   - `Sunnah`/`Sunno` vs `waajib`/`farad`: these are not synonyms in fiqh. Keep `Salaadaha waajibka ah` for the five obligatory prayers and `Salaadaha sunnaha ah` for voluntary/sunnah prayers. Do not label a voluntary prayer as `waajib`.
   - `Qada` (making up a missed prayer), `Qasr` (shortening on travel), and `Jam'` (combining) are fiqh terms; have the local religious reviewer approve every string that makes a ruling, especially “excused”, “missed”, and “late”.
   - `Adaan` (adhan) and `aqiim` (iqamah) are distinct; do not use `adaan` for “alarm” (use `digniin`/`saacadda digniinta`).
   - Write `Allah`/`Alle` and `Nabi`/`Nebi` consistently with the app’s chosen religious copy; the glossary does not standardize honorifics, which depend on the text’s audience.
9. **Dates and times.** Use Western digits and the device’s 12/24-hour convention; in Somalia the time zone is East Africa Time (UTC+3, `Africa/Mogadishu`) [S11]. Somali also has a traditional 12-hour clock counted from 6 o’clock (“saacadda Soomaaliga”), but an app with standard 24-hour/AM-PM time should not silently convert unless the user selects it; Qoraal explicitly supports this clock [S9]. Week start order is not uniform (Saturday-first traditional; Monday-first/Sunday-first in modern calendars); follow the device locale/setting.
10. **Consistency checklist.** Pick one spelling for each of these pairs and never mix them: `Xusuusin`/`Xasuusin`; `Sanad`/`Sannad`; `Duhur`/`Dhuhr`; `Maqrib`/`Maghrib`; `Cisha`/`Isha`; `Khalad`/`Qalad`; `Luuliyo`/`Luulyo`; `Sebteembar`/`Sebtembar`.

---

## 4. Quick reference: what not to use (or use only with care)

| Avoid in general UI | Why | Use instead |
|---|---|---|
| `Tirtir` for Cancel | Means delete/erase; user may think data is deleted | `Jooji` |
| `Baabi'i` for Cancel | Common Somali for destroy/wipe; stronger than Cancel | `Jooji`; reserve `Baabi'i`/`Tirtir` for destructive actions with confirmation |
| `Laal` for Cancel | Used by WordPress Somali glossary [S6], but dictionary sense is lift/suspend/annul a law [S2]; opaque to many app users | `Jooji` |
| `Kaydso` as a generic Save button | Autobenefactive “save/store for oneself” [S2]; sounds odd on a neutral dialog button | `Kaydi` |
| `Kaydi` for Archive/Backup | Conflicts with Save; users may not know whether the item is archived or just saved | `Kayd gaar ah` / `U wareeji kaydka` (archive); `Nuqul kayd ah` (backup) |
| `Xir` for Off | `Xir` = close/tie; for power/toggle state use `Dami`/`Dansan` | `Dami` (turn off), `Dansan` (off) |
| `Jooji` for Pause | `Jooji` = stop/halt; Pause should imply temporary | `Hakad` (Pause), `Sii wad` (Resume) |
| `Jajab` for a quick note/fragment | Means fragment/piece/broken part [S2][S3]; sounds like a broken item | `Qoraal gaaban` |
| `Kareeb` for Copy | WordPress glossary term [S6]; not transparent in general Somali | `Nuqul ka samee` |
| `Bixi` for Remove | WordPress term [S6]; also means pay/emit | `Ka saar` |
| `Dookh` for Optional | WordPress term [S6]; obscure | `Ikhtiyaari` |
| `Arkiifiyaha` for Archive | WordPress term [S6]; looks like “archiver” and is opaque | `Kayd gaar ah` |
| `Khaanado` for Category | Means compartments/boxes; less natural for app categories | `Qayb` / `Qaybaha` |
| `Guji` in instructions | Microsoft style guide says use input-neutral `dooro` for Select [S1] | `Dooro` (Select); `Taabo` only if touch-specific |
| `&` in Somali running text | Screen readers may misread; style guide requires `iyo` [S1] | `iyo` |
| English title case (`Kaydi Isbeddellada`) | Not natural Somali prose; Microsoft permits it but sentence case is safer | `Kaydi isbeddellada` |

---

## 5. Conflicts and recommendations

1. **Cancel: `Jooji` vs `Laal` vs `Baabi'i` vs `Tirtir`.**
   - **Evidence:** `Jooji` = halt/stop/prevent [S2][S3]; used for Cancel in StaffKhata (`Jooji wicitaanka` = Cancel call) [S10]. `Laal` is the WordPress Somali glossary equivalent [S6], but `laal` in dictionaries means lift/suspend/annul (a law) [S2][S3]. `Tirtir` = delete/erase [S3][S6][S8]. `Baabi'i` is common Somali for destroy/wipe (not found as a headword in the fetched dictionary lookups).
   - **Recommendation:** **`Jooji`** for every Cancel/No/Go-back dialog button. Reserve `Tirtir` for Delete, `Baabi'i`/`Tirtir` for wipe/destroy with explicit confirmation. Do not use `Laal` in the app unless a native reviewer specifically prefers it for legal/WordPress-style text.
2. **Save vs Archive vs Backup: `Kaydi` / `Kayd` / `Nuqul kayd ah`.**
   - **Evidence:** `kaydi` = store/save [S2][S3][S10]; `kayd` = reserve/storage/archive [S2][S3]; Qoraal uses `kayd gaar ah` for archive and `kayd` for storage [S9]; `nuqul kayd ah` = backup copy [S8]; `Kaydinta / soo celinta` = backup/restore [S6].
   - **Recommendation:** `Kaydi` = Save button; `Nuqul kayd ah` / `Kayd` = Backup (noun); `Kaydi`/`Samee nuqul kayd ah` = Back up; `Kayd gaar ah` = Archive section; `U wareeji kaydka` = Move to archive; `Soo celi`/`Dib u soo celi` = Restore. Do not use `Kaydso` for neutral Save.
3. **Edit: `Wax ka beddel` vs `Tafatir` vs `Beddel`.**
   - **Evidence:** `Wax ka beddel` is used for Edit in StaffKhata and `wax ka beddeshay` (edited) in Qoraal [S9][S10]. `Tafatir` = Edit in the WordPress glossary [S6]. `Beddel` = change/exchange/replace [S2][S3].
   - **Recommendation:** **`Wax ka beddel`** for the generic Edit button; `Tafatir` for editing written text if space is tight and the audience knows the term; `Beddel` for Change and `Ku beddel` for Replace. Keep `Beddel` out of the Edit button if it could be confused with toggling a setting.
4. **Copy: `Nuqul ka samee` vs `Kareeb` vs `Koobi`.**
   - **Recommendation:** **`Nuqul ka samee`** (action) / **`Nuqul`** (noun), attested by [S8][S9] and dictionary [S2][S3]. Avoid `Kareeb` [S6]. `Koobi` (loan) is understood but was not verified as a dictionary headword; if used, use it consistently.
5. **Remove: `Ka saar` vs `Bixi`.**
   - **Recommendation:** **`Ka saar`** (take out). Avoid `Bixi` [S6], which also means pay/emit.
6. **Optional: `Ikhtiyaari` vs `Dookh`.**
   - **Recommendation:** **`Ikhtiyaari`** (widely understood Arabic-derived Somali word). Avoid `Dookh` [S6]. `Ikhtiyaari` was not in the fetched dictionary headword checks; **needs review** only for exact spelling/license.
7. **Password: `Erayga sirta ah` vs `Furaha sirta ah` vs `Furasireed` vs `Ereykugal`.**
   - **Evidence:** Microsoft style guide uses `erayga sirta ah` [S1]; StaffKhata uses both `erayga sirta ah` and `furaha sirta ah` [S10]; Qaamuus.net uses `furaha sirta ah` [S8]; official NCA/AGA uses `Furasireed` [S5][S6]; WordPress uses `Ereykugal` [S6].
   - **Recommendation:** For a general consumer app, use **`Erayga sirta ah`** for password (and `Furaha sirta ah` only if the team prefers “key” imagery), and **`Furasireed`** when the text is specifically about cybersecurity/formal security settings. Do not mix all three in one screen. For PIN, use **`Lambar sir ah (PIN)`** [S8].
8. **Encryption: `Gamaamud` vs `Baaqxir`/`Xogxir` vs `Sirgelin`.**
   - **Evidence:** Jaantus uses `Gamaamud` (encryption) and `Gees ka gees gamaamudan` (end-to-end encrypted) [S7]; NCA/AGA official uses `Baaqxir` (encryption) and `Xogxir` (data encryption), with `Baaqfur` for decryption [S5]; Qaamuus.net uses `Sirgelin` [S8].
   - **Recommendation:** For a badge/status **`Gamaamudan`** (“encrypted”, [S7]) is the best-evidenced form; for the security settings heading use **`Baaqxir`** or **`Xogxir`** if aligning with NCA. Avoid `Sirgelin` as the primary term because it is a secondary glossary coinage, not an official AGA/NCA term.
9. **Privacy: `Asturnaan` vs `Gaaryeelidda xogta` vs `Khusuusiyad`.**
   - **Recommendation:** **`Asturnaan`** for the general Privacy setting/screen [S9][S3]; **`Gaaryeelidda xogta`** for “data privacy” in legal/policy copy [S7]. `Khusuusiyad` [S6] is less commonly used in Somali app UI.
10. **Azhari/WordPress terms vs general-app terms.** Azhari’s aggregator [S6] is valuable for discovering terms, but several WordPress equivalents (`Laal`, `Kareeb`, `Bixi`, `Dookh`, `Arkiifiyaha`, `Khaanado`, `Ereykugal`) are not the most natural choices for a consumer Android app. Prefer the forms used in StaffKhata, Qoraal, Microsoft’s style guide, and dictionaries.
11. **Error: `Khalad` vs `Qalad`.** Both are valid Somali spellings/forms; dictionaries and general usage favor `khalad` [S3], WordPress uses `Qalad` [S6]. Pick **`Khalad`** for consistency with dictionary sources.
12. **Month names.** There is real variation (`Janaayo/Jannaayo`, `Luuliyo/Luulyo`, `Agoosto/Ogosto`, `Sebteembar/Sebtembar`, `Nofeembar/Noofembar`, `Diseembar/Disembar`). Recommendation: use the section 2.2 set (`Janaayo … Diseembar`) everywhere, and do not mix variants across screens, notifications, and exported files.

---

## 6. Terms requiring review before release

The following have **no exact app-context or authoritative Somali attestation** in the fetched sources. They are recommended on the basis of verified roots/grammar, but must be reviewed by a native Somali speaker; fiqh-sensitive items also need a knowledgeable religious reviewer.

- **UI/state:** `Dheeraad` (More tab), `Dib`/`Ku noqo` (Back), `Wax ka beddel` vs `Tafatir` (Edit choice), `Ka saar` (Remove), `Undo = Ka noqo`, `Redo = Ku celi`, `View all = Eeg dhammaan`, `Create new = Cusub samee / Samee mid cusub`, `Got it = Waan fahmay`, `Optional = Ikhtiyaari`, `Required` field label, `Loading…`, `Saving…`, `Saved`, `Retry`, `Dismiss`, `Skip`, `Resume`, `Enabled`, `Disabled`, `Success` message, `Home = Hoy` as tab.
- **Journal:** `Qoraal` as “entry” in journal context, `Qoraal gaaban` (fragment), `Weydiin qoraal` (writing prompt), `Niyadda` (mood), `La jecel yahay` (favourite), `La dhejiyay` (pinned), `Taariikhda noocyada` (version history), `Tirada erayada` (word count), `Qoraalka` (body), `Xigasho` (quote).
- **Prayer/fiqh:** `Qada`, `Jam' = Kulmi (isku dar)`, `window = Muddada waqtiga`, `On time = Waqtigeeda`, `Late` status, `Missed = La seegay`, `Excused = Cudursan / Xaalad gaar ah`, `Not applicable = Lama khuseeyo`, `Unrecorded = Aan la diiwaangelin`, `Countdown = Waqtiga ka hadhay`, `Quiet hours = Saacadaha aamusnaanta`, and the label `Cibaado` for the broader “Spiritual” module.
- **Tasks/progress:** `Sanduuqa soo gelaya` (Inbox), `Taariikhda dhammaadka` (Due date), priority scale (`Hoose/Caadi/Sare/Degdeg`), `Hawl-hoosaad` (Subtask), `Joogte` / `Maalmaha isku xigta` (Streak), `Tallaabo muhiim ah` (Milestone), `Gaadho`/`La gaadhay` (Achieve/Achieved), `Ka fariiso` (Retire), `Kalandar` spelling/gender, `Kala saar`/`Habee` (Sort), `Khariidadda hawlaha` (Heatmap), `Dhaqdhaqaaq` (Activity), `Rikoorka gaarka ah` (Personal record), `Tirakoob` and `Tirakoobka qaybaha` (Statistics).
- **Security/backup:** `Qufulka abka` (App lock), `Koodhka sirta ah` (Passcode), `Aqoonsiga jirka` (Biometric), `Sawirka faraha` (Fingerprint), `Furaha soo celinta` (Recovery key), `Baaqxiran`/`Xogxiran` if used instead of `Gamaamudan`, `Screenshot protection = Ka-hortagga sawirshaashadda`, `Diagnostics = Baaritaan farsamo`, `Tirtir dhammaan xogta` (Wipe all data phrasing), `Isku dar` (Merge backup).
- **Phrases:** `Weli waxba ma jiraan`, `Halkan weli waxba kama jiraan`, `Qor si aad u raadiso`, `Wax dheeraad ah muuji`, `Wax yar muuji`, `Wax dheeraad ah baro`, `Ma hubtaa?` (confirm register).

**Reviewer checklist:** (1) native Somali editor checks every “needs review” string in-app on a small screen; (2) religious reviewer checks all prayer/fiqh labels and any explanatory text; (3) security reviewer checks backup/encryption/wipe confirmation copy; (4) QA checks long words do not truncate buttons (e.g. `Wax dheeraad ah muuji`, `Ka-hortagga sawirshaashadda`) and that `Xusuusin`/`Xasuusin` and month spellings are consistent.
