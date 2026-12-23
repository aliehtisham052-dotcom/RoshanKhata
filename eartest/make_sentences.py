#!/usr/bin/env python3
"""Writes sentences.tsv: 150 INVENTED Urdu shop sentences with the truth of each (no customer, no recording of anybody).
Columns: id, kind (entry/goods/ask), name (Urdu), roman, sum (number or empty), sumwords, side (gave/got/-), day, text."""
import csv, pathlib
N = [("بلال","Bilal"),("احمد","Ahmad"),("سلیم","Saleem"),("کامران","Kamran"),("نوید اختر","Naveed Akhtar"),("عمران","Imran"),
 ("شاہد","Shahid"),("رشید","Rasheed"),("طارق محمود","Tariq Mahmood"),("ناصر","Nasir"),("اکرم","Akram"),("جاوید","Javed"),
 ("وسیم","Waseem"),("فیصل","Faisal"),("عثمان","Usman"),("زاہد","Zahid"),("یاسین","Yaseen"),("منیر","Muneer"),("حنیف","Haneef"),
 ("اسلم","Aslam"),("ارشد","Arshad"),("خالد","Khalid"),("مدثر","Mudassar"),("شفیق","Shafiq"),("غلام رسول","Ghulam Rasool"),
 ("پرویز","Pervaiz"),("ندیم","Nadeem"),("بشیر","Bashir"),("صابر","Sabir"),("لیاقت","Liaqat")]
# (value, words): easy, compound, near-sounding pairs (37/47, 55/50, 25/35), and the shop's own forms (dedh, dhai, saade, sawa, "pachees sau")
S = [(500,"پانچ سو"),(5300,"پانچ ہزار تین سو"),(1200,"ایک ہزار دو سو"),(1500,"ڈیڑھ ہزار"),(2500,"ڈھائی ہزار"),(3500,"ساڑھے تین ہزار"),
 (750,"سات سو پچاس"),(12000,"بارہ ہزار"),(37000,"سینتیس ہزار"),(47000,"سینتالیس ہزار"),(55000,"پچپن ہزار"),(50000,"پچاس ہزار"),
 (25000,"پچیس ہزار"),(35000,"پینتیس ہزار"),(2500,"پچیس سو"),(1800,"اٹھارہ سو"),(100000,"ایک لاکھ"),(250000,"ڈھائی لاکھ"),
 (125000,"سوا لاکھ"),(8450,"آٹھ ہزار چار سو پچاس"),(6700,"چھ ہزار سات سو"),(9000,"نو ہزار"),(15600,"پندرہ ہزار چھ سو"),
 (300,"تین سو"),(20000,"بیس ہزار"),(4200,"چار ہزار دو سو"),(65000,"پینسٹھ ہزار"),(18000,"اٹھارہ ہزار"),(7000,"سات ہزار"),(150,"ڈیڑھ سو")]
E = [ # entry forms; side from the shop's seat
 ("{n} کو {s} روپے دیے","gave",""),("{n} سے {s} روپے لیے","got",""),("{n} نے {s} روپے دیے","got",""),
 ("{n} نے {s} واپس کیے","got",""),("{n} کو {s} کا ادھار دیا","gave",""),("کل {n} کو {s} روپے دیے","gave","yesterday"),
 ("{n} سے {s} وصول ہوئے","got",""),("{n} نے کل {s} روپے دیے","got","yesterday"),("میں نے {n} کو {s} روپے دیے","gave",""),
 ("پانچ دسمبر کو {n} سے {s} روپے لیے","got","5 Dec")]
G = [("{n} نے دو بوری یوریا {s} روپے میں لی","gave"),("{n} کو تین بوری ڈی اے پی {s} کی دی","gave"),("{n} کو ایک بوری ونڈا {s} روپے میں دی","gave"),
 ("{n} کو چار کلو بیج {s} روپے کا دیا","gave"),("{n} کو گندم کا بیج {s} کا ادھار دیا","gave")]
Q = ["{n} کا کتنا بقایا ہے","{n} نے آخری بار پیسے کب دیے","{n} کا نمبر کیا ہے","{n} کا حساب دکھاؤ","{n} سے کتنے پیسے لینے ہیں","{n} کے کتنے پیسے باقی ہیں"]
P = ["آج کتنی سیل ہوئی","یوریا کی کتنی بوریاں پڑی ہیں","آج کتنے پیسے آئے","کل کا منافع بتاؤ","کس کس سے پیسے لینے ہیں",
 "ڈی اے پی کا ریٹ کیا ہے","اس مہینے کا خرچہ کتنا ہے","دراز میں کتنے پیسے ہیں","سب سے زیادہ ادھار کس کا ہے","پچھلے ہفتے کی سیل بتاؤ"]
rows = []
def add(kind, n, s, side, day, text):
    rows.append([f"s{len(rows)+1:03d}", kind, n[0] if n else "", n[1] if n else "", s[0] if s else "", s[1] if s else "", side, day, text])
for i in range(90):
    f, side, day = E[i % 10]; n = N[(i * 7 + i // 30) % 30]; s = S[(i * 11 + i // 30 * 3) % 30]
    add("entry", n, s, side, day, f.format(n=n[0], s=s[1]))
for i in range(20):
    f, side = G[i % 5]; n = N[(i * 13 + 4) % 30]; s = S[(i * 7 + 5) % 30]
    add("goods", n, s, side, "", f.format(n=n[0], s=s[1]))
for i in range(30): add("ask", N[i], None, "-", "", Q[i % 6].format(n=N[i][0]))
for p in P: add("ask", None, None, "-", "", p)
assert len(rows) == 150 and len({r[8] for r in rows}) == 150
with open(pathlib.Path(__file__).with_name("sentences.tsv"), "w", encoding="utf-8", newline="") as f:
    w = csv.writer(f, delimiter="\t", lineterminator="\n"); w.writerow("id kind name roman sum sumwords side day text".split()); w.writerows(rows)
