# id: about want pick side not  (door=book)
C='''bal_person balance amount none in no | one person's account or what he owes ({name})
bal_person_yes balance yesno none in no | does {name} still owe / is he clear
bal_total balance amount none in no | the whole market's debt
bal_most balance who most in no | who owes the most
bal_least balance who least in no | who owes the least
bal_list balance list none in no | show all who owe
bal_over balance who none in no | who owes more than {n}
bal_village balance amount none in no | how much {village} owes
bal_village_which balance which most in no | which village owes most
bal_compare balance compare none in no | who of {name} and {name2} owes more
bal_count balance count none in no | how many people owe
bal_sup balance amount none out no | what the shop owes a supplier {company}
bal_sup_total balance amount none out no | all that the shop owes
bal_sup_who balance who most out no | which supplier the shop owes most
bal_old balance who first in no | whose debt is the oldest
pay_last payment date last in no | when {name} last paid
pay_last_amt payment amount last in no | how much {name}'s last payment was
pay_person payment amount none in no | how much {name} paid {when}
pay_person_yes payment yesno none in no | did {name} pay {when}
pay_total payment amount none in no | whole recovery {when}
pay_who payment who none in no | who paid {when}
pay_not payment who none in yes | who did not pay {when}
pay_most payment who most in no | who paid most {when}
pay_times payment count none in no | how many times {name} paid
pay_day payment which most in no | on which day or month recovery was most
pay_list payment list none in no | show {name}'s payments
pay_compare payment compare none in no | recovery of this period against the one before
sale_total sale amount none in no | sales {when}
sale_item_qty sale quantity none in no | how much {item} was sold {when}
sale_item_who sale who none in no | who took {item} {when}
sale_item_who_most sale who most in no | who took most {item}
sale_item_who_least sale who least in no | who bought least {when}
sale_not sale who none in yes | which customer bought nothing {when}
sale_item_not sale which none in yes | which goods do not sell
sale_best sale which most in no | which item or company sold most {when}
sale_worst sale which least in no | which item or company sold least {when}
sale_person_what sale list none in no | what {name} took {when}
sale_person_last sale date last in no | when {name} last took goods or {item}
sale_person_first sale date first in no | since when {name} buys
sale_person_qty sale quantity none in no | how much {item} {name} took
sale_day sale which most in no | on which day or month sales were highest
sale_count sale count none in no | how many bills or customers {when}
sale_compare sale compare none in no | sales of this period against the one before
sale_company_who sale who most in no | who buys most of {company}'s goods
sale_why sale reason none in no | why sales went down
pur_total purchase amount none out no | how much was bought {when}
pur_company purchase amount none out no | how much came from {company} {when}
pur_least purchase which least out no | from which company least came {when}
pur_most purchase which most out no | from which company or what most was bought
pur_item_last purchase date last out no | when {item} last came
pur_item_who purchase who none out no | from which supplier {item} came
pur_item_qty purchase quantity none out no | how much {item} came {when}
pur_list purchase list none out no | show the bills of {company}
pur_cheapest purchase who least out no | who gave {item} cheapest
pur_due purchase list none out no | which supplier bills are to be paid
stock_item stock quantity none none no | how much {item} is left
stock_yes stock yesno none none no | is {item} there
stock_low stock which none none no | what is running out
stock_out stock which none none yes | what is not there any more
stock_list stock list none none no | show the stock
stock_most stock which most none no | of what there is most
exp_which expiry which none none no | what expires soon or {when}
exp_item expiry date none none no | when {item} expires
exp_count expiry count none none no | how many batches have expired
price_item price rate none none no | the selling rate of {item}
price_credit price rate none none no | the credit rate or cash rate of {item}
price_last_buy purchase rate last out no | at what rate {item} was last bought
price_last_sold sale rate last in no | at what rate {item} was last sold to {name}
spend_total expense amount none out no | expenses {when}
spend_kind expense amount none out no | spent on one thing (electricity, rent, tea, petrol) {when}
spend_most expense which most out no | on what most was spent
spend_list expense list none out no | show the expenses
cash_now cash amount none none no | how much is in the drawer
cash_close cash yesno none none no | was the day closed / does the drawer match
profit_total profit amount none none no | profit {when}
profit_item profit which most none no | on which item profit is highest
profit_compare profit compare none none no | profit against the period before
profit_why profit reason none none no | why profit is low
chq_in cheque count none in no | how many received cheques are to be banked {when}
chq_in_amt cheque amount none in no | worth of the received cheques
chq_bounce cheque who none in no | whose cheque bounced
chq_date cheque date none in no | when {name}'s cheque is due
chq_out cheque amount none out no | cheques the shop gave, to be paid {when}
ins_missed instalment who none in yes | who did not pay his instalment
ins_next instalment date none in no | when {name}'s next instalment is
ins_left instalment amount none in no | how much of {name}'s instalments is left
ins_list instalment list none in no | show the instalment plans
ret_total return amount none none no | worth of goods returned {when}
ret_what return which none none no | what came back {when}
ret_who return who none none no | who returned goods
staff_absent staff count none none no | how many days {name} was absent {when}
staff_who staff who none none yes | which worker did not come today
staff_adv staff amount none out no | how much advance {name} took
staff_pay staff amount none out no | {name}'s salary or what is left to pay him
ord_come order yesno none none no | did the order come
ord_list order list none none no | which orders are open
sch_left scheme quantity none none no | how much of {company}'s target is left
sch_got scheme amount none none no | what reward was earned in the scheme
cus_phone customer list none none no | {name}'s phone or address, who he is
cus_count customer count none none no | how many customers there are
cus_new customer count none none no | how many new customers {when}
pro_who promise who none in no | who promised to pay {when}
pro_when promise date none in no | which day {name} promised'''
# other doors: about=none want=none pick=none not=no
O='''help_how help none | how to do something in the app (add a customer, entry, product, make a bill, return, close the day, merge two accounts, print, share)
help_where help none | where a screen or a button is
help_set help none | change a setting (language, text size, lock, shop name, logo, reminders, dark look)
help_safe help none | backup, restore, lost phone, is my data safe, offline
help_what help none | what a feature or screen of the app is for
help_wrong help none | undo or correct a mistake, something in the app does not work
do_gave do out | write: gave {name} money or goods on credit {n}
do_got do in | write: {name} paid {n}
do_spend do out | write an expense of {n}
do_bill do none | make a bill, a quotation or an order now
do_remind do none | send or prepare a reminder for {name}
do_add do none | add a customer, a product or a cheque now
do_open do none | open a screen or {name}'s page
do_note do none | keep a note, remember this for me
term_mean term none | the meaning of a business word
term_diff term none | the difference between two business words
talk_hi talk none | greetings and how are you
talk_bye talk none | thanks, praise, goodbye
talk_who talk none | who are you, what can you do, who made you
talk_feel talk none | tired, sad, worried, happy, bored
talk_advice talk none | general advice: how to ask for money politely, grow the shop, deal with a bad payer, should I give credit
talk_joke talk none | a joke, a saying, small talk
talk_bad talk none | annoyed with the assistant, wrong answer
out_fact outside none | weather, news, politics, sport, general knowledge, market rates'''
