package com.medstudy.app

data class Subject(
    val id: Int,
    val uz: String,
    val ru: String,
    val en: String
)

data class StudyResource(
    val title: String,
    val subject: String,
    val kind: String,
    val summary: String,
    val icon: String
)

data class LatinTerm(val latin: String, val uz: String, val note: String)

val studyResources = listOf(
    StudyResource("Hujayra membranasi", "Gistologiya", "Konspekt", "Membrananing tuzilishi, fosfolipid qavati va moddalarning membrana orqali tashilishi.", "📘"),
    StudyResource("Yurak sikli", "Normal fiziologiya", "Taqdimot", "Sistola va diastola bosqichlari, yurak klapanlari va sikl davomiyligiga kirish.", "🖼️"),
    StudyResource("Fermentlar va kataliz", "Biokimyo", "Konspekt", "Fermentlarning biologik katalizator sifatidagi roli va faollikka ta’sir qiluvchi omillar.", "📘"),
    StudyResource("Antibiotiklardan oqilona foydalanish", "Farmakologiya", "Taqdimot", "Antimikrob preparatlarni o‘rganish uchun tasnif va xavfsiz qo‘llash tamoyillari.", "🖼️"),
    StudyResource("Bakteriya hujayrasining tuzilishi", "Mikrobiologiya", "Konspekt", "Prokariot hujayra qismlari va ularning mikrobiologiyadagi ahamiyati.", "📘"),
    StudyResource("Anamnez yig‘ish asoslari", "Ichki kasalliklar", "Konspekt", "Bemor shikoyatlari va kasallik tarixini tizimli ravishda qayd etish bo‘yicha o‘quv qo‘llanma.", "📘"),
    StudyResource("Bolalarda o‘sish ko‘rsatkichlari", "Bolalar kasalliklari", "Taqdimot", "Bolalar o‘sishi va rivojlanishini baholashga kirish. Klinik qarorlar uchun mustaqil qo‘llanmaydi.", "🖼️")
)

private val basicLatinTerms = listOf(
    LatinTerm("Os", "suyak", "Ot, III turlanish (os, ossis)"),
    LatinTerm("Ossa", "suyaklar", "Os so‘zining ko‘plik shakli"),
    LatinTerm("Articulatio", "bo‘g‘im", "Ot, III turlanish"),
    LatinTerm("Musculus", "mushak", "Ot, II turlanish"),
    LatinTerm("Cor", "yurak", "Ot, III turlanish"),
    LatinTerm("Pulmo", "o‘pka", "Ot, III turlanish"),
    LatinTerm("Hepar", "jigar", "Ot, III turlanish"),
    LatinTerm("Ren", "buyrak", "Ot, III turlanish"),
    LatinTerm("Vena", "vena", "Ot, I turlanish"),
    LatinTerm("Arteria", "arteriya", "Ot, I turlanish"),
    LatinTerm("Nervus", "nerv", "Ot, II turlanish"),
    LatinTerm("Caput", "bosh", "Ot, III turlanish"),
    LatinTerm("Aqua", "suv", "Ot, I turlanish"),
    LatinTerm("Albus", "oq", "Sifat, I–II turlanish"),
    LatinTerm("Dexter", "o‘ng", "Sifat, I–II turlanish"),
    LatinTerm("Sinister", "chap", "Sifat, I–II turlanish")
)

val subjects = listOf(
    Subject(1, "Anatomiya", "Анатомия", "Anatomy"),
    Subject(2, "Normal fiziologiya", "Нормальная физиология", "Normal Physiology"),
    Subject(3, "Gistologiya", "Гистология", "Histology"),
    Subject(4, "Biokimyo", "Биохимия", "Biochemistry"),
    Subject(5, "Patologik anatomiya", "Патологическая анатомия", "Pathological Anatomy"),
    Subject(6, "Patologik fiziologiya", "Патологическая физиология", "Pathophysiology"),
    Subject(7, "Farmakologiya", "Фармакология", "Pharmacology"),
    Subject(8, "Mikrobiologiya", "Микробиология", "Microbiology"),
    Subject(9, "Ichki kasalliklar", "Внутренние болезни", "Internal Medicine"),
    Subject(10, "Bolalar kasalliklari", "Детские болезни", "Pediatrics"),
    Subject(
        11,
        "Operativ jarrohlik va topografik anatomiya",
        "Оперативная хирургия и топографическая анатомия",
        "Operative Surgery and Topographic Anatomy"
    )
)


/** Display order is the author's learning sequence, shared by all interface languages. */
data class TopicTitle(val uz: String, val ru: String, val en: String)
/** First Anatomy section, shown before Osteology: the introductory reading and its quiz. */
val anatomyIntroTitle = TopicTitle("Anatomiyaga kirish", "Введение в анатомию", "Introduction to anatomy")
/** Pathophysiology tree: Cardiovascular diseases → Cardiac pathology → Ischemic heart disease. */
val cardiovascularTitle = TopicTitle("Yurak qon tomir kasalliklari", "Сердечно-сосудистые заболевания", "Cardiovascular diseases")
val cardiacPathologyTitle = TopicTitle("Yurak patologiyasi", "Патология сердца", "Cardiac pathology")
val ischemicHeartTitle = TopicTitle("Yurak ishemik kasalliklari", "Ишемическая болезнь сердца", "Ischemic heart disease")
/** Former sample topics (subject to topic title); their rows are deleted on upgrade. */
val retiredSampleTopics = listOf("Patologik fiziologiya" to "Yallig‘lanish: asosiy tushunchalar")
val spineTitle = TopicTitle("Umurtqa pog‘onasi anatomiyasi", "Анатомия позвоночного столба", "Anatomy of the vertebral column")
val spineSections = listOf(
    TopicTitle("Umumiy tushunchalar", "Общие сведения", "General concepts"),
    TopicTitle("Bo‘yin umurtqasi", "Шейные позвонки", "Cervical vertebrae"),
    TopicTitle("Ko‘krak umurtqasi", "Грудные позвонки", "Thoracic vertebrae"),
    TopicTitle("Bel umurtqasi", "Поясничные позвонки", "Lumbar vertebrae"),
    TopicTitle("Dumg‘aza-dum umurtqasi", "Крестец и копчик", "Sacrum and coccyx")
)

/** Additional anatomical vocabulary; Uzbek glosses are editorial, not an official TA translation. */
private val additionalLatinTerms = """
Vertebra|umurtqa|Osteologiya
Columna vertebralis|umurtqa pog‘onasi|Osteologiya
Vertebra cervicalis|bo‘yin umurtqasi|Osteologiya
Vertebra thoracica|ko‘krak umurtqasi|Osteologiya
Vertebra lumbalis|bel umurtqasi|Osteologiya
Atlas|birinchi bo‘yin umurtqasi|Osteologiya
Axis|ikkinchi bo‘yin umurtqasi|Osteologiya
Os sacrum|dumg‘aza suyagi|Osteologiya
Os coccygis|dum suyagi|Osteologiya
Corpus vertebrae|umurtqa tanasi|Osteologiya
Arcus vertebrae|umurtqa ravog‘i|Osteologiya
Foramen vertebrale|umurtqa teshigi|Osteologiya
Processus spinosus|qirrali o‘siq|Osteologiya
Processus transversus|ko‘ndalang o‘siq|Osteologiya
Discus intervertebralis|umurtqalararo disk|Bo‘g‘imlar
Costa|qovurg‘a|Osteologiya
Sternum|to‘sh suyagi|Osteologiya
Clavicula|o‘mrov suyagi|Osteologiya
Scapula|kurak suyagi|Osteologiya
Humerus|yelka suyagi|Osteologiya
Radius|bilakning nur suyagi|Osteologiya
Ulna|tirsak suyagi|Osteologiya
Femur|son suyagi|Osteologiya
Patella|tizza qopqog‘i|Osteologiya
Tibia|katta boldir suyagi|Osteologiya
Fibula|kichik boldir suyagi|Osteologiya
Talus|oshiq suyagi|Osteologiya
Calcaneus|tovon suyagi|Osteologiya
Os coxae|chanoq suyagi|Osteologiya
Ilium|yonbosh suyagi|Osteologiya
Ischium|quymich suyagi|Osteologiya
Pubis|qov suyagi|Osteologiya
Cranium|kalla suyagi|Osteologiya
Mandibula|pastki jag‘ suyagi|Osteologiya
Maxilla|yuqori jag‘ suyagi|Osteologiya
Os frontale|peshona suyagi|Osteologiya
Os parietale|tepa suyagi|Osteologiya
Os temporale|chakka suyagi|Osteologiya
Os occipitale|ensa suyagi|Osteologiya
Os sphenoidale|ponasimon suyak|Osteologiya
Os ethmoidale|g‘alvirsimon suyak|Osteologiya
Cartilago|tog‘ay|Bo‘g‘imlar
Ligamentum|boylam|Bo‘g‘imlar
Tendo|pay|Mushaklar
Fascia|fassiya, mushak pardasi|Mushaklar
Diaphragma|diafragma|Mushaklar
Musculus biceps brachii|yelkaning ikki boshli mushagi|Mushaklar
Musculus triceps brachii|yelkaning uch boshli mushagi|Mushaklar
Musculus deltoideus|deltasimon mushak|Mushaklar
Musculus trapezius|trapetsiyasimon mushak|Mushaklar
Musculus masseter|chaynov mushagi|Mushaklar
Cerebrum|katta miya|Nerv tizimi
Cerebellum|miyacha|Nerv tizimi
Truncus encephali|miya ustuni|Nerv tizimi
Medulla oblongata|uzunchoq miya|Nerv tizimi
Medulla spinalis|orqa miya|Nerv tizimi
Dura mater|qattiq miya pardasi|Nerv tizimi
Pia mater|yumshoq miya pardasi|Nerv tizimi
Ganglion|nerv tuguni|Nerv tizimi
Plexus|chigal|Nerv tizimi
Aorta|aorta|Yurak-qon tomir tizimi
Atrium dextrum|o‘ng bo‘lmacha|Yurak-qon tomir tizimi
Atrium sinistrum|chap bo‘lmacha|Yurak-qon tomir tizimi
Ventriculus dexter|o‘ng qorincha|Yurak-qon tomir tizimi
Ventriculus sinister|chap qorincha|Yurak-qon tomir tizimi
Myocardium|yurak mushak qavati|Yurak-qon tomir tizimi
Pericardium|yurak xaltasi|Yurak-qon tomir tizimi
Vena cava superior|yuqori kovak vena|Yurak-qon tomir tizimi
Vena cava inferior|pastki kovak vena|Yurak-qon tomir tizimi
Nasus|burun|Nafas tizimi
Pharynx|halqum|Nafas va hazm tizimi
Larynx|hiqildoq|Nafas tizimi
Trachea|kekirdak|Nafas tizimi
Bronchus|bronx|Nafas tizimi
Pleura|o‘pka pardasi|Nafas tizimi
Lingua|til|Hazm tizimi
Dens|tish|Hazm tizimi
Oesophagus|qizilo‘ngach|Hazm tizimi
Gaster|me’da, oshqozon|Hazm tizimi
Intestinum tenue|ingichka ichak|Hazm tizimi
Intestinum crassum|yo‘g‘on ichak|Hazm tizimi
Duodenum|o‘n ikki barmoq ichak|Hazm tizimi
Jejunum|och ichak|Hazm tizimi
Ileum|yonbosh ichak|Hazm tizimi
Caecum|ko‘richak|Hazm tizimi
Appendix vermiformis|chuvalchangsimon o‘simta|Hazm tizimi
Rectum|to‘g‘ri ichak|Hazm tizimi
Pancreas|me’da osti bezi|Hazm tizimi
Vesica biliaris|o‘t pufagi|Hazm tizimi
Peritoneum|qorin pardasi|Hazm tizimi
Lien|taloq|Limfa tizimi
Ureter|siydik nayi|Siydik tizimi
Vesica urinaria|siydik pufagi|Siydik tizimi
Urethra|siydik chiqarish kanali|Siydik tizimi
Cortex renalis|buyrakning po‘stloq moddasi|Siydik tizimi
Medulla renalis|buyrakning mag‘iz moddasi|Siydik tizimi
Oculus|ko‘z|Sezgi a’zolari
Auris|quloq|Sezgi a’zolari
Retina|to‘r parda|Sezgi a’zolari
Cornea|shox parda|Sezgi a’zolari
Cutis|teri|Qoplovchi tizim
Epidermis|terining ustki qavati|Qoplovchi tizim
Glandula|bez|Umumiy anatomiya
Collum|bo‘yin|Tana qismlari
Thorax|ko‘krak qafasi|Tana qismlari
Abdomen|qorin|Tana qismlari
Pelvis|chanoq|Tana qismlari
Brachium|yelka|Tana qismlari
Antebrachium|bilak|Tana qismlari
Manus|qo‘l panjasi|Tana qismlari
Crus|boldir|Tana qismlari
Pes|oyoq panjasi|Tana qismlari
Anterior|oldingi|Yo‘nalish sifatlari
Posterior|orqa|Yo‘nalish sifatlari
Superior|yuqorigi|Yo‘nalish sifatlari
Inferior|pastki|Yo‘nalish sifatlari
Medialis|o‘rtalik tekisligiga yaqin|Yo‘nalish sifatlari
Lateralis|yon tomondagi|Yo‘nalish sifatlari
Proximalis|tanaga yoki boshlanish joyiga yaqin|Yo‘nalish sifatlari
Distalis|tanadan yoki boshlanish joyidan uzoq|Yo‘nalish sifatlari
Superficialis|yuzaki|Yo‘nalish sifatlari
Profundus|chuqur|Yo‘nalish sifatlari
Longus|uzun|Shakl sifatlari
Brevis|kalta|Shakl sifatlari
Magnus|katta|Shakl sifatlari
Parvus|kichik|Shakl sifatlari
Major|kattaroq|Shakl sifatlari
Minor|kichikroq|Shakl sifatlari
""".trimIndent().lines().map { line ->
    val (latin, uz, category) = line.split('|')
    LatinTerm(latin, uz, category)
}
val latinTerms = (basicLatinTerms + additionalLatinTerms).sortedBy { it.latin.lowercase(java.util.Locale.ROOT) }
