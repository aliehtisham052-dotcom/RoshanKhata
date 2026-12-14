# O1: 21 class -> kind statements (owner ki manzoori ke liye)

Har line: class, zabaan, sawal ka matlab (Roman Urdu), aur chatbot ise kis kind mein samjhe. Aap ki "haan" se in rows par `label=owner` lagega.

1. HC-06 (Arabi): "is hafte / is mahine customers se kitna paisa wasool hua" -> collected
2. HC-06 (Farsi): "is hafte / is mahine customers se kitna paisa wasool hua" -> collected
3. HC-06 (Indonesian): "is mahine ki wasooli (penagihan) kitni hui" -> collected
4. HC-14 (Misri Arabi): "aaj kya hai / aaj kitni tareekh hai" (din aur tareekh) -> date_time
5. HC-14 (Misri Arabi): "aaj mujhe kya karna hai / aaj kya pending hai" -> today_summary
6. HC-14 (Bangla): "poore khaate ka khulasa dikhao" -> book_summary
7. HC-07 (Farsi): "aaj / kal ke kharche (makharej) batao" -> cashbook_today
8. HC-07 (Indonesian): "aaj / kal ke kharche (biaya) batao" -> cashbook_today
9. HC-08 (Sindhi): "aaj / is mahine kitna kamaya, kitna nafa hua" -> profit
10. HC-08 (Indonesian): "aaj / is mahine munafa (untungnya) kitna hai" -> profit
11. HC-09 (Arabi): "is hafte / is mahine counter ki kitni raseedein (sale) banin" - ginti, raqam nahi -> tickets_today
12. HC-09 (Farsi): "is hafte / is mahine counter ki kitni raseedein (sale) banin" - ginti, raqam nahi -> tickets_today
13. HC-10 (Khaleeji Arabi): "aaj / is hafte supplier se kaun sa maal aaya" -> deliveries
14. HC-10 (Indonesian): "jo maal dukaan par bheja gaya (dikirim) woh aaya ya nahi" -> deliveries
15. HC-03 (Sindhi): "{NAME} ko udhaar kahan tak de sakte hain (us ki had)" -> party_limit
16. HC-05 (Arabi): "aaj ke khareed ke bill (supplier ke bill) dikhao" -> bills_today
17. HC-16 (Farsi): "tum mujhe kis naam se bulate ho" -> owner_name
18. HC-17 (Arabi): "{NAME} ki adaigi kab aani hai (kab dega)" -> party_when_pays
19. HC-18 (Indonesian): "meri maloomat (informasi) mehfooz hai? kaun dekh sakta hai" -> privacy
20. HC-11 (Farsi): "kaun se maal ki tareekh (expiry) khatam hone wali hai" -> expiring
21. HC-13 (Sindhi): "aaj app mein kya kaam hua, kis ne kya badla ya mitaya" -> activity

Misaal: line 11 ka matlab hai ke "is mahine kitni raseedein kateen?" par chatbot raseedon ki GINTI bataye (tickets_today), kul bikri ki raqam (sales_period) nahi.
