package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cards on the app's own figures as they SHIP (23 Dec 2026, BC-2100, BC-2940): each is reached by five ways or more of asking in Roman Urdu,
 * Urdu and English through the whole reader, and none of them takes a question of a figure, a name or a span. Every sentence is invented.
 */
class HudhudAppFiguresWaysTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf("Kamran Traders", "Saleem Raza", "Tahir Mehmood").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private fun read(said: String, lang: String) = Hudhud.understand(said, names, HudhudRealPages.forApp(lang), lang, goods, null)

    private val asleep = HudhudKnowledgeAtoms.ALL.map { if (it.module == 9) it.copy(status = KnowStatus.DRAFT) else it }

    /** The card a sentence is to reach, its language, and the ways of asking. */
    private val ways = """
        K901 ur-Latn: net balance kaise banta hai | khalis baqaya kaise nikalta hai | kul baqaya kis hisaab se banta hai | net balance mein kya kya shamil hai | app net balance kaise nikalti hai
        K901 ur: خالص بقایا کیسے بنتا ہے | نیٹ بیلنس کیسے نکلتا ہے | خالص بقایا میں کیا شامل ہے | کل بقایا کس حساب سے بنتا ہے | ایپ خالص بقایا کیسے نکالتی ہے
        K901 en: how do you calculate my net balance | how do you work out the net balance | what is included in net balance | how does the app calculate net balance | how is my net balance worked out
        K902 ur-Latn: lena hai aur dena hai mein farq | lena aur dena kaise banta hai | lena hai aur dena hai ka kya matlab hai | lene aur dene mein kya farq hai | lena aur dena kaise ginte hain
        K902 ur: لینا ہے اور دینا ہے میں کیا فرق ہے | لینا اور دینا کیسے بنتا ہے | لینا ہے اور دینا ہے کا مطلب | لینا اور دینا میں فرق | لینا اور دینا کیسے گنا جاتا ہے
        K902 en: what is the difference between to get and to give | how are to get and to give calculated | what does to get and to give mean | how is to get and to give worked out | difference between to get and to give
        K903 ur-Latn: kisi ka baqaya kaise banta hai | ek gahak ka baqaya kaise nikalta hai | customer ka balance kaise nikalta hai | party ka baqaya kis hisaab se banta hai | gahak ka baqaya kaise nikalte ho
        K903 ur: کسی کا بقایا کیسے بنتا ہے | ایک گاہک کا بقایا کیسے نکلتا ہے | گاہک کا بقایا کیسے بنتا ہے | ایک شخص کا بقایا کس حساب سے بنتا ہے | گاہک کا بقایا کیسے نکالتے ہیں
        K903 en: how is a customer's balance calculated | how do you work out a customer's balance | how is a party's balance worked out | how does the app calculate a customer's balance | how is a customer balance counted
        K904 ur-Latn: chalta hua baqaya kya hota hai | running balance kaise banta hai | baqaya kaise badalta hai | running balance ka matlab kya hai | chalta hua balance kaise nikalta hai
        K904 ur: چلتا ہوا بقایا کیا ہوتا ہے | رننگ بیلنس کیسے بنتا ہے | بقایا کیسے بدلتا ہے | چلتا ہوا بیلنس کا مطلب | چلتا ہوا بقایا کیسے نکلتا ہے
        K904 en: what does running balance mean | how is the running balance calculated | how does a balance change | how does the running balance work | what is a running balance
        K905 ur-Latn: munafa kaise nikalte ho | munafa kaise banta hai | munafa kis hisaab se nikalta hai | munafa mein kya kya shamil hai | app munafa kaise nikalti hai | profit kaise calculate karte ho | tum munafa kaise ginte ho
        K905 ur: منافع کیسے بنتا ہے | منافع کیسے نکالتے ہو | منافع کس حساب سے نکلتا ہے | منافع میں کیا کیا شامل ہے | ایپ منافع کیسے نکالتی ہے
        K905 en: how is profit calculated | how do you work out profit | how does the app calculate profit | what is included in the profit | how do you calculate my profit
        K906 ur-Latn: sales report ka munafa kaise banta hai | gross profit aur net profit mein farq | majmui munafa aur khalis munafa mein kya farq hai | sales report ka profit kaise nikalta hai | gross aur net profit ka kya matlab hai
        K906 ur: سیلز رپورٹ کا منافع کیسے بنتا ہے | مجموعی منافع اور خالص منافع میں کیا فرق ہے | مجموعی اور خالص منافع میں فرق | سیلز رپورٹ کا منافع کیسے نکلتا ہے | گراس پرافٹ اور نیٹ پرافٹ میں کیا فرق ہے
        K906 en: what is the difference between gross profit and net profit | how is profit in the sales report calculated | difference between gross and net profit | what do gross and net profit mean | how is the sales report profit worked out
        K907 ur-Latn: munafe ki jagah dash kyun hai | profit ki jagah dash kyun aata hai | munafa dash kyun dikhta hai | khalis munafa dash kyun hai | sales report mein munafe ki jagah dash kyun hai
        K907 ur: منافع کی جگہ ڈیش کیوں ہے | منافع ڈیش کیوں ہے | خالص منافع کی جگہ ڈیش کیوں آتا ہے | سیلز رپورٹ میں منافع کی جگہ ڈیش کیوں ہے | منافع کی جگہ ڈیش کا مطلب
        K907 en: why is profit shown as a dash | why is there a dash in place of profit | why does net profit show a dash | what does a dash in profit mean | why is net profit a dash
        K908 ur-Latn: munafe mein kaun sa kharch ginta hai | munafe se kaun sa kharch katta hai | profit mein kaun sa kharcha ginta hai | munafe ke kharch mein kya kya shamil hai | munafe se kaun kaun se kharche katte hain
        K908 ur: منافع میں کون سا خرچ گنا جاتا ہے | منافع سے کون سا خرچ کٹتا ہے | منافع کے خرچ میں کیا شامل ہے | منافع سے کون سے خرچے کٹتے ہیں | منافع میں کون سا خرچ شامل ہے
        K908 en: which expenses are counted in profit | which expenses come off the profit | what expenses are taken off profit | which expenses are included in profit | how are expenses in profit counted
        K909 ur-Latn: stock ki maliyat kaise banti hai | stock ki qeemat kaise nikalti hai | maal ki maliyat kis hisaab se banti hai | stock ki maliyat mein kya shamil hai | stock value kaise nikalte hain
        K909 ur: اسٹاک کی مالیت کیسے بنتی ہے | اسٹاک کی قیمت کیسے نکلتی ہے | مال کی مالیت کیسے نکلتی ہے | اسٹاک کی مالیت میں کیا شامل ہے | اسٹاک کی مالیت کیسے نکالتے ہیں
        K909 en: how is stock value calculated | how do you work out the stock value | what is included in stock value | how does the app calculate stock value | how is the value of stock worked out
        K910 ur-Latn: stock kitne din chalega ye kaise nikalta hai | maal kitne din chalega kaise nikalta hai | stock ke din kaise ginte hain | app kaise ginti hai ke stock kitne din chalega | stock kitne din chalega kis hisaab se nikalta hai
        K910 ur: اسٹاک کتنے دن چلے گا یہ کیسے نکلتا ہے | مال کتنے دن چلے گا کیسے نکلتا ہے | اسٹاک کتنے دن چلے گا کس حساب سے نکلتا ہے | اسٹاک کے دن کیسے نکلتے ہیں | اسٹاک کتنے دن چلے گا کیسے گنا جاتا ہے
        K910 en: how are the days of stock left calculated | how is days of stock left worked out | how do you calculate how long the stock lasts | how does the app work out how long stock will last | how do you work out days of stock left
        K911 ur-Latn: order ki miqdaar kaise nikalti hai | order ki miqdar kaise banti hai | app order ki miqdaar kaise nikalti hai | order ki miqdaar kis hisaab se nikalti hai | suggested order kaise banta hai
        K911 ur: آرڈر کی مقدار کیسے نکلتی ہے | آرڈر کی مقدار کیسے بنتی ہے | آرڈر کی مقدار کس حساب سے نکلتی ہے | ایپ آرڈر کی مقدار کیسے نکالتی ہے | آرڈر کی مقدار کیسے نکالتے ہو
        K911 en: how is the order quantity worked out | how is the reorder quantity calculated | how does the app suggest an order quantity | how do you work out the order quantity | how is a suggested order calculated
        K912 ur-Latn: pending cheque ka matlab | due cheque kya hota hai | cheque ki halat ka kya matlab hai | cheque status ka matlab | pending cheque kya hota hai
        K912 ur: پینڈنگ چیک کا مطلب | ڈیو چیک کیا ہوتا ہے | چیک کی حالت کا کیا مطلب ہے | زیر التوا چیک کا مطلب | پینڈنگ چیک کیا ہوتا ہے
        K912 en: what does pending cheque mean | what is a due cheque | what do the cheque states mean | what does cheque status mean | what is a pending cheque
        K913 ur-Latn: cheque se baqaya kab badalta hai | cheque likhne se baqaya badalta hai | cheque clear karne par kya hota hai | cheque clear hone par baqaya kab badalta hai | kya cheque likhne se baqaya kam hota hai
        K913 ur: چیک سے بقایا کب بدلتا ہے | چیک لکھنے سے بقایا بدلتا ہے | چیک کلیئر کرنے پر کیا ہوتا ہے | چیک کلیئر ہونے پر بقایا کب بدلتا ہے | کیا چیک لکھنے سے بقایا کم ہوتا ہے
        K913 en: when does a cheque change the balance | what happens when a cheque is cleared | does a cheque change the balance | what happens when I clear a cheque | does writing a cheque change the balance
        K914 ur-Latn: qist plan kaise ginta hai | qist plan kaise kaam karta hai | qiston ka plan kaise kaam karta hai | plan ka hisaab kaise banta hai | qist plan ka hisaab kaise hota hai
        K914 ur: قسط پلان کیسے کام کرتا ہے | قسطوں کا پلان کیسے کام کرتا ہے | قسط پلان کیسے گنا جاتا ہے | قسط پلان کا مطلب | قسط پلان کیسے بنتا ہے
        K914 en: how does an instalment plan work | how is an instalment plan counted | how does the installment plan work | how do instalment plans work | what does instalment plan mean
        K915 ur-Latn: plan kab due hota hai | due plan ka matlab | due qist kya hoti hai | due plan kise kehte hain | due plan kya hota hai
        K915 ur: پلان کب ڈیو ہوتا ہے | ڈیو پلان کا مطلب | ڈیو قسط کیا ہوتی ہے | ڈیو پلان کسے کہتے ہیں | ڈیو پلان کیا ہوتا ہے
        K915 en: when is a plan due | what does due plan mean | what does a due plan mean | what is a due plan | when does a plan become due
        K916 ur-Latn: purana udhaar kaise ginta hai | udhaar kitna purana hai ye kaise ginta hai | purana udhaar kaise nikalta hai | udhaar kitna purana hai kaise nikalta hai | purane udhaar ka hisaab kaise hota hai
        K916 ur: پرانا ادھار کیسے گنا جاتا ہے | ادھار کتنا پرانا ہے یہ کیسے نکلتا ہے | پرانا ادھار کیسے نکلتا ہے | ادھار کتنا پرانا ہے یہ کیسے گنا جاتا ہے | پرانا ادھار کس حساب سے نکلتا ہے
        K916 en: how are old dues counted | how is it worked out how old dues are | how do you work out how old dues are | how are old dues calculated | how does the app count old dues
        K917 ur-Latn: payment radar kaise kaam karta hai | radar kaise kaam karta hai | payment radar kya hota hai | payment radar ka matlab | radar kis hisaab se banta hai
        K917 ur: پیمنٹ ریڈار کیسے کام کرتا ہے | ریڈار کیسے کام کرتا ہے | پیمنٹ ریڈار کیا ہوتا ہے | پیمنٹ ریڈار کا مطلب | ریڈار کا کیا مطلب ہے
        K917 en: how does the payment radar work | how does the radar work | what is the payment radar | what does payment radar mean | how is the payment radar worked out
        K918 ur-Latn: der se dene walon mein kaun ginta hai | late payer kaun ginta hai | late payers kaise ginte hain | der se dene wale kaise ginte hain | late payer kise kehte hain
        K918 ur: دیر سے دینے والوں میں کون گنا جاتا ہے | دیر سے دینے والے کسے کہتے ہیں | دیر سے دینے والے کیسے گنے جاتے ہیں | لیٹ پیئر کسے کہتے ہیں | دیر سے دینے والے کا مطلب
        K918 en: who is counted as a late payer | how are late payers counted | what does late payer mean | who counts as a late payer | how do you work out late payers
        K919 ur-Latn: ek shakhs ka hissa kaise nikalta hai | udhaar mein ek shakhs ka hissa kaise banta hai | ek shakhs ka hissa kis hisaab se nikalta hai | ek gahak ka hissa kaise nikalta hai | udhaar mein ek shakhs ka hissa ka matlab
        K919 ur: ایک شخص کا حصہ کیسے نکلتا ہے | ادھار میں ایک شخص کا حصہ کیسے بنتا ہے | ایک شخص کا حصہ کس حساب سے نکلتا ہے | ایک شخص کا حصہ کا مطلب | ایک گاہک کا حصہ کیسے نکلتا ہے
        K919 en: how is one party's share calculated | how is one customer's share worked out | what does one customer's share mean | how do you work out one party's share | how does the app calculate one customer's share
        K920 ur-Latn: galla kaise banta hai | galle ka hisaab kaise banta hai | galle mein kitna hona chahiye ye kaise nikalta hai | galle ka cash kaise ginta hai | app galla kaise nikalti hai
        K920 ur: گلہ کیسے بنتا ہے | گلے کا حساب کیسے بنتا ہے | گلے میں کتنا ہونا چاہیے یہ کیسے نکلتا ہے | گلہ کس حساب سے نکلتا ہے | گلے کا حساب کیسے نکلتا ہے
        K920 en: how is cash in the drawer worked out | how is the drawer calculated | how do you work out what should be in the drawer | what is counted in the drawer | how does the app work out cash in the drawer
        K921 ur-Latn: day close ka farq kaise nikalta hai | galla kam ka matlab | galla zyada ka kya matlab hai | day close ka farq kya hota hai | din band karne ka farq kaise nikalta hai
        K921 ur: ڈے کلوز کا فرق کیسے نکلتا ہے | گلہ کم کا مطلب | گلہ زیادہ کا کیا مطلب ہے | ڈے کلوز کا فرق کیا ہوتا ہے | ڈے کلوز کا فرق کیسے بنتا ہے
        K921 en: how is the day close difference calculated | what does drawer short mean | what does drawer over mean | how is day close difference worked out | how do you work out the day close difference
        K922 ur-Latn: cashbook ka farq kaise nikalta hai | cashbook ka net kaise banta hai | cashbook ka jor kaise banta hai | cashbook ka net kya hota hai | cashbook ka hisaab kaise banta hai
        K922 ur: کیش بک کا فرق کیسے نکلتا ہے | کیش بک کا خالص کیسے بنتا ہے | کیش بک کا حساب کیسے بنتا ہے | کیش بک کا جوڑ کیسے بنتا ہے | کیش بک کا فرق کیا ہوتا ہے
        K922 en: how is cashbook net calculated | what does cashbook net mean | how is the cashbook net worked out | how do you work out the cashbook net | how is net in the cashbook calculated
        K923 ur-Latn: supplier ko dena kaise ginta hai | supplier ka baqaya kaise banta hai | suppliers ka baqaya kaise nikalta hai | supplier ko dena kaise banta hai | supplier ka baqaya kaise nikalte hain
        K923 ur: سپلائر کو دینا کیسے گنا جاتا ہے | سپلائر کا بقایا کیسے بنتا ہے | سپلائر کا بقایا کیسے نکلتا ہے | سپلائر کو دینا کیسے بنتا ہے | سپلائر کا بقایا کیسے نکالتے ہیں
        K923 en: how are supplier dues counted | how are supplier dues calculated | how do you calculate supplier dues | how do you work out supplier dues | how is a supplier's balance calculated
        K924 ur-Latn: order aur bill mein farq | purchase order aur bill mein kya farq hai | order aur supplier bill mein farq | purchase order kya hota hai | order aur bill mein kya farq hai
        K924 ur: آرڈر اور بل میں کیا فرق ہے | آرڈر اور بل میں فرق | پرچیز آرڈر کیا ہوتا ہے | پرچیز آرڈر اور بل میں کیا فرق ہے | آرڈر اور سپلائر بل میں فرق
        K924 en: difference between a purchase order and a bill | what is the difference between an order and a bill | what is a purchase order | what does purchase order mean | difference between order and bill
        K925 ur-Latn: points kaise ginte hain | loyalty points kaise bante hain | points kis hisaab se bante hain | points kaise milte hain | points ka hisaab kaise hota hai
        K925 ur: پوائنٹس کیسے بنتے ہیں | پوائنٹس کا حساب کیسے بنتا ہے | پوائنٹس کیسے ملتے ہیں | لائلٹی پوائنٹس کیسے بنتے ہیں | پوائنٹس کیسے گنے جاتے ہیں
        K925 en: how are loyalty points counted | how are points calculated | how do loyalty points work | how do points work | how are points worked out
        K926 ur-Latn: wapsi ki raqam kaise banti hai | wapsi ka hisaab kaise banta hai | return ka hisaab kaise banta hai | wapas aaye maal ki raqam kaise banti hai | wapsi ki raqam kis hisaab se nikalti hai
        K926 ur: واپسی کی رقم کیسے بنتی ہے | واپسی کا حساب کیسے بنتا ہے | واپسی کی رقم کیسے نکلتی ہے | واپسی کی رقم کس حساب سے نکلتی ہے | واپس آئے مال کی رقم کیسے بنتی ہے
        K926 en: how is a return calculated | how is the return amount worked out | how does a return work | how is a return counted | how do you work out the return amount
        K927 ur-Latn: tankhwah kaise banti hai | mahine ki tankhwah kaise nikalti hai | staff ki tankhwah kis hisaab se banti hai | salary kaise calculate hoti hai | mulazim ki tankhwah kaise nikalte ho
        K927 ur: تنخواہ کیسے بنتی ہے | مہینے کی تنخواہ کیسے نکلتی ہے | تنخواہ کس حساب سے بنتی ہے | اسٹاف کی تنخواہ کیسے بنتی ہے | ملازم کی تنخواہ کیسے نکالتے ہیں
        K927 en: how is salary calculated | how do you work out a month's salary | how is staff salary calculated | how does the app calculate salary | how is a month's salary worked out
        K928 ur-Latn: cash flow ka andaza kaise banta hai | agle tees din ka cash kaise nikalta hai | agle mahine ka cash andaza kaise banta hai | cash flow ka andaza kis hisaab se nikalta hai | cash flow ke andaze mein kya kya shamil hai
        K928 ur: کیش فلو کا اندازہ کیسے بنتا ہے | کیش فلو کا اندازہ کیسے نکلتا ہے | کیش فلو کا اندازہ کس حساب سے نکلتا ہے | اگلے تیس دن کا کیش کیسے نکلتا ہے | کیش فلو کے اندازے میں کیا شامل ہے
        K928 en: how is the cash flow outlook worked out | how is the cash flow outlook calculated | what is included in the cash flow outlook | how do you work out the cash flow outlook | how is the cash flow estimate calculated
        K929 ur-Latn: mahine ka muqabla kaise banta hai | pichhle mahine se muqabla kaise hota hai | is mahine ka pichhle mahine se muqabla kaise banta hai | mahine ka muqabla kis hisaab se banta hai | mahine ka muqabla kaise nikalta hai
        K929 ur: مہینے کا مقابلہ کیسے بنتا ہے | پچھلے مہینے سے مقابلہ کیسے ہوتا ہے | اس مہینے کا پچھلے مہینے سے مقابلہ کیسے بنتا ہے | مہینے کا مقابلہ کیسے نکلتا ہے | مہینے کا مقابلہ کس حساب سے بنتا ہے
        K929 en: how is the month comparison worked out | how is the month comparison calculated | what does month comparison mean | how does the app calculate the month comparison | how does the month comparison work
        K930 ur-Latn: recycle bin ki entry total mein ginti hai | recycle bin ka hisaab kaise hota hai | kya recycle bin ki entry total mein ginti hai | recycle bin wali entry baqaye mein ginti hai | bin mein gayi entry baqaye mein ginti hai
        K930 ur: ری سائیکل بن کی انٹری ٹوٹل میں گنتی ہے | کیا ری سائیکل بن کی انٹری ٹوٹل میں گنتی ہے | ری سائیکل بن کی انٹری بقایے میں گنی جاتی ہے | ری سائیکل بن کا حساب کیسے ہوتا ہے | ری سائیکل بن والی انٹری بقایے میں گنتی ہے
        K930 en: are recycle bin entries counted | do recycle bin entries count in the total | are entries in the recycle bin counted | does the recycle bin count in the balance | do entries in the recycle bin count
        K931 ur-Latn: ghanti kya batati hai | bell kya batati hai | ghanti kaise kaam karti hai | ghanti mein kya kya aata hai | bell mein kya kya aata hai
        K931 ur: گھنٹی کیا بتاتی ہے | گھنٹی کیسے کام کرتی ہے | گھنٹی میں کیا کیا آتا ہے | گھنٹی میں کیا آتا ہے | بیل کیا بتاتی ہے
        K931 en: what does the bell tell | how does the bell work | what does the bell show | what goes into the bell | what does the bell mean
        K932 ur-Latn: andaza aur hisaab mein farq | andaza ka matlab | andaza aur asal mein kya farq hai | andaza kya hota hai | andaza aur hisaab mein kya farq hai
        K932 ur: اندازہ اور حساب میں کیا فرق ہے | اندازہ کا مطلب | اندازہ اور حساب میں فرق | اندازہ کیا ہوتا ہے | اندازہ کا کیا مطلب ہے
        K932 en: what does estimate and actual mean | what does an estimate mean | what is the meaning of an estimate | what is the difference between estimate and actual | difference between estimate and actual
    """

    /** Questions of figures, names and spans, and orders: with the cards or without them, the same reading, and never a card. */
    private val figures = """
        ur-Latn: munafa kitna hua | munafa kitna hai | is mahine ka munafa | aaj ka munafa batao | pichhle mahine ka munafa kya hai | munafa dikhao | munafa kyun kam hua | is mahine munafa kaisa raha | khalis munafa kitna hai | Urea ka munafa | net balance | net balance kitna hai | kul baqaya kitna hai | kul baqaya kya hai | kul kitna lena hai | kul kitna dena hai | Kamran Traders ka baqaya | Kamran Traders ka baqaya kitna hai | Saleem Raza se kitna lena hai | gahak ka baqaya dikhao | stock ki maliyat kitni hai | stock ki maliyat kya hai | stock value | Urea ka stock | Urea kitne din chalegi | DAP ka kitna order dun | kya kya mangwana hai | kaun si cheez kam hai | pending cheque kitne hain | pending cheque dikhao | due cheque kaun se hain | aaj kaun sa cheque due hai | kis ki qist due hai | due qist dikhao | qist plan dikhao | purana udhaar dikhao | purana udhaar kitna hai | kis ka udhaar sab se purana hai | late payers | kaun der se deta hai | der se dene wale dikhao | payment radar dikhao | payment radar kholo | Saleem Raza kab dega | sab se bara gahak kaun hai | galla kitna hai | galle mein kitna cash hai | galle mein kitna hona chahiye | galla gino | day close karo | aaj galla kam kyun hai | cashbook dikhao | cashbook mein aaj kitna aaya | supplier ko kitna dena hai | suppliers ka baqaya kitna hai | supplier ka baqaya dikhao | aakhri order kya hai | order dikhao | Saleem Raza ke points kitne hain | points kitne hain | aaj wapsi kitni hui | wapsi dikhao | tankhwah kitni baqi hai | is mahine ki tankhwah kitni di | agle 30 din mein kitna aana hai | cash flow dikhao | is mahine ka muqabla dikhao | recycle bin kholo | recycle bin mein kya hai | ghanti mein kya hai | alerts dikhao | Saleem Raza ko 500 diye | Tahir Mehmood se 500 liye | 500 ka kharcha likho | kharcha kitna hua | is mahine kharch kitna hua | sales report dikhao | aaj ki sale kitni hui | qist kab due hoti hai | sab se bara udhaar kis ka hai | munafa kitna banta hai | munafa kitna nikla | tankhwah kab deni hai | wapsi kaise karun | order kaise banaun | qist plan kaise banaun | cheque kaise likhun | galla kaise ginun | points kaise dun | mera munafa kitna hai | meri tankhwah kitni banti hai | gahak ka baqaya kaise dekhun | cheque clear karo | app band karo | mera kul baqaya | stock kitne din chalega | kitna mangwana hai
        ur: منافع کتنا ہوا | اس مہینے کا منافع | آج کا منافع بتاؤ | منافع دکھاؤ | منافع کیوں کم ہوا | خالص منافع کتنا ہے | خالص بقایا کتنا ہے | کل بقایا کتنا ہے | مجھے کتنا ملنا ہے | کل کتنا لینا ہے | کل کتنا دینا ہے | اسٹاک کی مالیت کتنی ہے | پینڈنگ چیک کتنے ہیں | ڈیو چیک دکھاؤ | کس کی قسط ڈیو ہے | پرانا ادھار دکھاؤ | پیمنٹ ریڈار دکھاؤ | گلے میں کتنا کیش ہے | گلہ کتنا ہے | کیش بک دکھاؤ | سپلائر کو کتنا دینا ہے | آخری آرڈر کیا ہے | پوائنٹس کتنے ہیں | آج واپسی کتنی ہوئی | تنخواہ کتنی باقی ہے | کیش فلو دکھاؤ | ری سائیکل بن کھولو | گھنٹی میں کیا ہے | خرچ کتنا ہوا | آج کی سیل کتنی ہوئی | قسط کب ڈیو ہوتی ہے | گلے میں کتنا ہونا چاہیے | میرا منافع کتنا ہے | قسط پلان کیسے بناؤں | واپسی کیسے کروں | اسٹاک کتنے دن چلے گا | گاہک کا بقایا دکھاؤ | چیک کلیئر کرو
        en: how much profit this month | what is my profit | what was my profit today | show my profit | why did profit fall | what is my net profit | what is my net balance | show net balance | how much is to get | who owes me most | what is my stock value | how much is my stock worth | how many cheques are pending | show pending cheques | which cheques are due | which instalment is due | show old dues | how much is overdue | show the payment radar | who pays late | show late payers | how much cash is in the drawer | how much should be in the drawer | is the drawer short | show the cashbook | how much do i owe suppliers | what is the last order | how many points does Saleem Raza have | how much was returned today | how much salary is left to pay | show cash flow | how much will come in the next 30 days | compare this month with last month | open the recycle bin | what is in the recycle bin | show alerts | how much did i spend this month | what are my expenses | show the sales report | how much did i sell today | what is Kamran Traders's balance | when is an instalment due | what should be in the drawer | what is the day close difference | how do you compare this month with last month | how do I add an order | how do I make an instalment plan | how do I return goods | how do I count the drawer | what is my supplier balance | which cheque is pending
    """

    private fun rows(s: String): List<Pair<String, List<String>>> = s.trim().lines().map { l ->
        l.substringBefore(": ").trim() to l.substringAfter(": ").split(" | ").map { it.trim() }
    }

    @Test fun `every released card is reached five ways in each of three languages`() {
        val all = rows(ways)
        val ids = HudhudKnowledgeAtoms.ALL.filter { it.module == 9 && it.answers }.map { it.id }
        assertEquals(ids.flatMap { id -> listOf("ur-Latn", "ur", "en").map { "$id $it" } }, all.map { it.first })
        val wrong = all.flatMap { (head, list) ->
            assertTrue(head, list.toSet().size >= 5)
            val (id, lang) = head.split(' ')
            list.mapNotNull { q ->
                val got = read(q, lang)
                if ((got as? Ask.Knowledge)?.atom == id) null else "$id: $q -> $got"
            }
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test fun `a question of a figure, a name or a span is read as it was before the cards`() {
        val moved = rows(figures).flatMap { (lang, list) ->
            list.mapNotNull { q ->
                val now = read(q, lang)
                val before = HudhudKnowledge.withTable(asleep) { read(q, lang) }
                if (now == before && (now as? Ask.Knowledge)?.atom?.startsWith("K9") != true) null else "$q: $before -> $now"
            }
        }
        assertEquals(moved.joinToString("\n"), 0, moved.size)
    }
}
