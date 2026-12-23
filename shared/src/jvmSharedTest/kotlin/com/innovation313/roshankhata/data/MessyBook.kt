package com.innovation313.roshankhata.data

/**
 * A book as a real shop's phone fills it (23 Dec 2026, BC-2650): about four hundred customers brought in from a phone's contacts,
 * sixty products and eight staff. EVERY name here is invented; none is a real person's, a customer's or the owner's. The tests before
 * this used books of six tidy names, so a greeting that is right there ("haan ji, assalam o alaikum") was never asked of a book that
 * holds a "Haan Ji", a "Salam", a "G", an "Aaa", a number for a name, and a dozen men called "... Bhai".
 *
 * One fixture for every test that needs a crowded book: small talk ([HudhudGeneralTalkTest]) and the shop's questions alike.
 * The order and the ids are fixed: customers from 1, products from 5001, staff from 9001.
 */
object MessyBook {

    /** Names that are also words people say: a yes, a greeting, a calling, a thanks, a day, a feeling. The traps. */
    private val TALK_WORDS = listOf(
        "Haan", "Haan Ji", "Han", "Hanji", "Haan G", "Ji", "Jee", "G", "Ji Bhai", "Jee Mart", "Acha", "Acha Khan", "Achi Baji", "Theek Hai Traders", "Ok",
        "Okay Store", "Hello", "Hi", "Hello Shop", "Salam", "Salaam Bhai", "Abdul Salam", "Abdus Salam Kot Falak", "Aslam", "Aslam Ji", "Islam Din",
        "Salma Baji", "Shukria", "Shukar Din", "Shukriya Store", "Mehrban", "Meharban Ali", "Khush", "Khushi", "Khushi Muhammad", "Khair Din", "Khairiyat",
        "Bas", "Bus Adda", "Nahi", "Na", "No", "No Name", "Yes", "Kya", "Kaisa", "Kal Wala", "Aaj Traders", "Aap", "Tum", "Hum Mart", "Main Bazar", "Mera Bhai",
        "Mera Number", "Naya Number", "Purana Number", "Number 2", "Time Centre", "Waqt Khan", "Subah Noor", "Shaam Lal", "Mausam Khan", "Barish Ali", "Garmi",
        "Maaf Ali", "Sorry", "Good Luck", "Good Man", "Best Friend", "Dost", "Dost Muhammad", "Yaar", "Yar Muhammad", "Jan", "Jaan", "Jani", "Janu", "Jan Muhammad",
        "Bhai", "Bhai Jan", "Bhai Ji", "Bhai Lahore", "Bhaijaan", "Baji", "Bhabhi", "Baba Ji", "Mian Ji", "Khan Ji", "Ustad Ji", "Hafiz Ji", "Sardar Ji", "Haji Sahib",
        "Haji", "Hafiz", "Hafiz Allah Ditta", "Allah Ditta", "Allah Rakha", "Allah Wasaya", "Khuda Bakhsh", "Sir", "Sir Ji", "Janab", "Janab Khan", "Sahib", "Sahab Ji",
        "Boss", "Boss 2", "Chacha", "Chacha Kala", "Mama", "Mamu", "Nana", "Abu", "Abu Ji", "Ammi", "Ammi Ji", "Ghar", "Home", "Dukan", "Office", "Roshan", "Roshan Din",
        "Noor", "Chand", "Sona", "Moti", "Raja", "Rani", "Malik", "Malik Sahib", "Master", "Doctor", "Dr", "Dr Sahib", "Pir Sahib", "Ghalat Number", "Wrong Number",
        "Sahi Ram", "Sach Ali", "Sunny", "Suno", "Batao", "Dekho", "Chup Shah", "Fine Cloth", "Great Tailor", "Welcome Hotel", "Bye", "Test", "Test 1", "Hudhud Khan",
        "Thak", "Neend", "Bore Wala", "Joke", "Latifa", "Latifa Bibi", "Latif", "Kahani", "Gana", "Cricket Club", "Hansi", "Udas"
    )

    /** The same traps in Urdu script, and a few in Hindi. */
    private val TALK_WORDS_SCRIPT = listOf(
        "ہاں", "ہاں جی", "جی", "جی بھائی", "اچھا", "اچھا خان", "ٹھیک", "سلام", "سلام بھائی", "عبدالسلام", "عبد السلام", "اسلام دین", "اسلم", "علی", "علیم", "شکریہ",
        "شکر دین", "خوش", "خوشی محمد", "خیر دین", "مہربان", "بس", "نہیں", "کیا", "آپ", "میرا بھائی", "دوست", "دوست محمد", "یار محمد", "جان", "جانی", "بھائی", "بھائی جان",
        "باجی", "بابا جی", "میاں جی", "حاجی", "حاجی صاحب", "حافظ", "حافظ جی", "اللہ دتہ", "اللہ رکھا", "خدا بخش", "جناب", "صاحب", "استاد", "چاچا", "ماموں", "امی", "ابو",
        "گھر", "دکان", "روشن", "نور", "ملک صاحب", "ڈاکٹر", "صبح", "شام", "موسم خان", "وقت", "لطیفہ", "لطیف", "نیند", "معاف علی", "الف", "ا", "हाँ जी", "जी", "सलाम", "भाई",
        "अच्छा", "राम जी", "खुश", "नमस्ते"
    )

    /** One letter, repeated letters, numbers, signs: what a hurried thumb saves. */
    private val SCRAPS = listOf(
        "A", "B", "M", "S", "Z", "Aa", "Aaa", "AAA Pump", "Aaaa", "Bb", "Xyz", "Abc", "Mm", "K2", "7", "786", "1234", "555", "0300 1234567", "03001234568", "+923001234567",
        "0300-7654321", ".", "..", "-", "?", "Ali.", "Ali..", "Ali 1", "Ali 2", "Ali (2)", "Ali new", "Ali New 2", "Ali Old", "Ali*", "Ali #3", "M.Ali", "M Ali", "Ch.", "Ch Sb",
        "😊 Ali", "Kaka 😎", "***", "N/A", "Unknown", "Customer", "Customer 1", "Party", "Naam", "New", "New 1", "Cash", "Udhaar Wala", "Purana Khata"
    )

    /** Tradesmen as a phone keeps them. */
    private val TRADES = listOf(
        "Doodh Wala", "Bijli Wala", "Pani Wala", "Load Wala", "Gas Wala", "Tractor Wala", "Rickshaw Rafiq", "Loader Sadiq", "Mistri Bashir", "Electric Jameel", "Plumber Nasir",
        "Darzi Yousaf", "Nai Akram", "Al Noor Traders", "Al Madina Store", "Bismillah Traders", "Madina Karyana", "Subhan Allah Traders", "Masha Allah Hotel", "Inshallah Motors",
        "New Zam Zam Agro", "Super Seeds", "Kissan Dost", "Star Mobile", "City Medical", "Friends Autos", "Brothers Cloth", "Punjab Tent", "Green Agri (Kotla)", "Zamindar Agency",
        "نیو بسم اللہ ٹریڈرز", "مدینہ کریانہ", "دودھ والا", "بجلی والا", "کسان دوست", "المدینہ سٹور"
    )

    private val FIRST = listOf(
        "Akbar", "Bashir", "Danish", "Ejaz", "Faisal", "Ghulam", "Hamid", "Imran", "Javed", "Kashif", "Liaqat", "Mansha", "Nadeem", "Pervaiz", "Qasim", "Rafiq", "Sajid", "Tahir", "Usman", "Waseem"
    )
    private val TAIL = listOf("Bhai", "Kot Falak", "(Chak 999)", "Nai Abadi", "S/O Mansha", "Ch", "Sb")

    private val FIRST_SCRIPT = listOf("اکبر", "بشیر", "دانش", "فیصل", "حامد", "عمران", "جاوید", "کاشف", "رفیق", "ساجد", "طاہر", "وسیم")
    private val TAIL_SCRIPT = listOf("بھائی", "کوٹ فلک والا")

    /** Customers and suppliers, about four hundred; ids from 1 in this order. */
    val names: List<Hudhud.Name> by lazy {
        val all = TALK_WORDS + TALK_WORDS_SCRIPT + SCRAPS + TRADES +
            TAIL.flatMapIndexed { t, tail -> FIRST.filterIndexed { i, _ -> (i + t) % 3 == 0 }.map { "$it $tail" } } +
            TAIL_SCRIPT.flatMap { tail -> FIRST_SCRIPT.map { "$it $tail" } }
        all.distinct().mapIndexed { i, n -> Hudhud.Name(i + 1L, n, "0300%07d".format(1_000_000 + i)) }
    }

    /** Sixty products, some of them called by everyday words. */
    val goods: List<Hudhud.Name> by lazy {
        listOf(
            "Urea", "DAP", "Potash", "Super Urea 50kg", "Zinc", "Gypsum", "Beej Gandum", "Beej Makai", "Spray Super", "Spray 100ml", "Wanda", "Khal", "Choker", "Cheeni", "Chai 200g",
            "Chai Patti", "Doodh", "Biscuit", "Time Biscuit", "Good Day Biscuit", "Khushi Soap", "Salam Soap", "Subah Tea", "Shukar Gur", "Namak", "Mirch", "Haldi", "Chawal", "Aata", "Ghee",
            "Oil 1L", "Surf", "Sabun", "Tez Patti", "Joker Toffee", "Bas Candy", "Fine Tissue", "Hello Gum", "Yes Cola", "Pani Bottle", "Juice", "Battery", "Bulb", "Tar", "Pipe",
            "Rassi", "Bori Khali", "Kaghaz", "Pen", "Copy", "یوریا", "چینی", "نمک", "چائے", "صابن", "آٹا", "گھی", "Item 1", "Naya Maal", "Misc"
        ).mapIndexed { i, n -> Hudhud.Name(5001L + i, n) }
    }

    /** Eight of staff. */
    val staff: List<Hudhud.Name> by lazy {
        listOf("Chota", "Ustad Kala", "Munshi Ji", "Raju", "Haan Bhai", "Salman", "اچھو", "Bhai Akram").mapIndexed { i, n -> Hudhud.Name(9001L + i, n) }
    }

    /** The ids of every customer saved under exactly [name]. */
    fun idsOf(vararg name: String): List<Long> = names.filter { it.name in name }.map { it.id }
}
