#!/usr/bin/env python3
"""Greenfield Stories: Blutgeld / Blood Money. Writes the campaign for Storybound into the modpack.

    python3 story/campaign.py            writes pack/overrides/config/storybound/greenfield_stories
"""
from dsl import *

OUT = ROOT / 'pack/overrides/config/storybound/greenfield_stories'
S = Story(OUT)
doc = lambda d: {'type': 'give_document', 'document': rid(d)}
pay = lambda n: cmd(f'streetlife money @s add {n}')
gun = lambda g: cmd(f'streetlife gun @s {g}')
ammo = lambda a, n: cmd(f'streetlife ammo @s {a} {n}')
own = lambda c: cmd(f'streetlife owncar @s {c}')
def title(id, head, sub, stay=70):
    return {'type': 'title', 'title': S.tx(f'title.{id}', head), 'subtitle': S.tx(f'title.{id}.sub', sub), 'fade_in': 10, 'stay': stay, 'fade_out': 20}
def tip(id, text, key=None):
    return {'type': 'show_tip', 'text': S.tx(f'tip.{id}', text), **({'keybind': key} if key else {})}

# ---------------------------------------------------------------- people

at = lambda p: PEOPLE[p]['pos']
S.person('rosa', ('Rosa Delgado', 'Rosa Delgado'), at('rosa'), chatter=[
    ('Der Kaffee ist von gestern. Die Rechnungen auch.', 'The coffee is from yesterday. So are the bills.'),
    ('Wenn es quietscht, ist es noch nicht kaputt.', 'If it squeaks, it is not broken yet.'),
    ('Danny hat nie einen Schlüssel zurückgehängt. Nie.', 'Danny never hung a key back up. Never.')])
S.person('mack', ('Onkel Mack', 'Uncle Mack'), at('mack'), chatter=[
    ('Anfassen kostet nichts. Mitnehmen schon.', 'Touching is free. Taking is not.'),
    ('Die Uhr ist echt. Der Vorbesitzer war es nicht.', 'The watch is genuine. The previous owner was not.'),
    ('Dreißig Meter bis zur Bank. Dreißig Jahre schau ich sie mir an.', 'Thirty metres to the bank. Thirty years I have been looking at it.')])
S.person('chispa', ('Chispa', 'Chispa'), at('chispa'), chatter=[
    ('Zu laut gibt es nicht. Nur zu alt.', 'There is no too loud. Only too old.'),
    ('Wer bremst, zahlt die Reifen.', 'Whoever brakes pays for the tyres.')])
S.person('yuki', ('Yuki Tanabe', 'Yuki Tanabe'), at('yuki'), chatter=[
    ('Das WLAN hier heißt „NSA Transporter 3“. Das bin ich.', 'The wifi here is called "NSA van 3". That is me.'),
    ('Psst. Bibliothek.', 'Shh. Library.')])
S.person('hale', ('Captain Hale', 'Captain Hale'), at('hale'), chatter=[
    ('Weitergehen.', 'Move along.'), ('Diese Stadt ist sicher, weil ich es sage.', 'This city is safe because I say so.')])
S.person('priest', ('Pater Tobias', 'Father Tobias'), at('priest'), chatter=[
    ('Jeder in dieser Stadt hat etwas zu beichten. Die meisten rufen vorher ihren Anwalt an.', 'Everyone in this city has something to confess. Most of them call their lawyer first.')])
S.person('whitlock', ('Preston Whitlock', 'Preston Whitlock'), [4744.5, 72, -2957.5])
S.person('yuki_free', ('Yuki Tanabe', 'Yuki Tanabe'), [-2572.5, 69, 458.5])
S.person('viktor', ('Viktor Sokolow', 'Viktor Sokolov'))
S.person('danny', ('Danny', 'Danny'))
S.person('voice', ('Unbekannte Nummer', 'Unknown number'))
S.person('phone', ('Aufträge', 'Jobs'))

def appear(id, skin):
    return {'type': 'spawn_entity', 'entity': 'streetlife:npc', 'pos': S.contacts[id], 'tag': 'npc_' + id, 'unique': True, 'name': S.names[id], 'nbt': {'skin': skin}}

# ---------------------------------------------------------------- documents

S.document('danny_letter', 'letter', ('Dannys Brief', "Danny's letter"), ("""
*Für {color:#7a1f1f}dich{/}, falls du doch noch kommst.*

Wenn du das hier liest, hat Pater Tobias Wort gehalten und ich nicht.

Ich hatte gesagt, ich steige aus. Das war keine Lüge, nur zu spät. Ich habe Wagen gefahren, ohne zu fragen, was im Kofferraum liegt. Dann habe ich einmal nachgesehen.

Es hängt alles zusammen: die Docks, das Geld, die neuen Türme in Ashfield. Ich habe Kassetten versteckt, acht Stück. Lach nicht. Ein Kassettendeck kann niemand hacken.

Geh zu {color:#7a1f1f}Mack{/}. Er schuldet mir etwas, und er hasst es, Schulden zu haben.

Und verkauf auf keinen Fall die Werkstatt.

*D.*""", """
*For {color:#7a1f1f}you{/}, in case you come after all.*

If you are reading this, Father Tobias kept his word and I did not.

I said I was getting out. That was no lie, only too late. I drove cars without asking what was in the boot. Then, once, I looked.

It all hangs together: the docks, the money, the new towers in Ashfield. I hid tapes, eight of them. Don't laugh. Nobody can hack a tape deck.

Go and see {color:#7a1f1f}Mack{/}. He owes me, and he hates owing.

And whatever you do, don't sell the garage.

*D.*"""))
S.document('ledger', 'book', ('Das Kassenbuch', 'The ledger'), ("""
**Kassenbuch E. Krantz**

*März.* Hafen, bar: 410.000. Weiter an W.D., Rechnung „Erdarbeiten“.

*April.* Hafen, bar: 655.000. Weiter an W.D., Rechnung „Gutachten“.

*Mai.* Hafen, bar: 1.120.000. Weiter an W.D., Rechnung „Beratung Bürgernähe“.
---page---
**Laufende Kosten**

V.S., Sicherheit: 40.000
Los Cuervos, Straße: 12.000
Pier Kings, Lager: 15.000
{color:#7a1f1f}Capt. E.H., Ruhe: 60.000{/}

*Notiz:* E.H. möchte künftig in Goldmünzen bezahlt werden. V.S. nennt das „süß“.
---page---
*Juni.* D. stellt Fragen über Fahrten vom 3., 9. und 14.

V.S. informiert. E.H. informiert.

{color:#7a1f1f}Posten D. geschlossen.{/}""", """
**Ledger of E. Krantz**

*March.* Harbour, cash: 410,000. On to W.D., invoice "earthworks".

*April.* Harbour, cash: 655,000. On to W.D., invoice "surveys".

*May.* Harbour, cash: 1,120,000. On to W.D., invoice "community consulting".
---page---
**Running costs**

V.S., security: 40,000
Los Cuervos, street: 12,000
Pier Kings, storage: 15,000
{color:#7a1f1f}Capt. E.H., quiet: 60,000{/}

*Note:* E.H. would like to be paid in gold coins from now on. V.S. calls this "cute".
---page---
*June.* D. is asking about the runs of the 3rd, 9th and 14th.

V.S. informed. E.H. informed.

{color:#7a1f1f}Item D. closed.{/}"""))
S.document('manifest', 'contract', ('Frachtbrief 417', 'Manifest 417'), ("""
**HOT QUAY, EASTPORT**
Container 417

*Absender:* Sokolow Marine Services
*Empfänger:* {color:#7a1f1f}Whitlock Development, Ashfield{/}
*Inhalt laut Papieren:* Fliesen, italienisch
*Inhalt:* siehe Rückseite

Auf der Rückseite steht nur eine Zahl mit sehr vielen Nullen und, in Dannys Handschrift:

*„Er baut seine Türme aus unserem Viertel.“*""", """
**HOT QUAY, EASTPORT**
Container 417

*Shipper:* Sokolov Marine Services
*Consignee:* {color:#7a1f1f}Whitlock Development, Ashfield{/}
*Contents as declared:* Tiles, Italian
*Contents:* see reverse

On the back there is only a number with a great many zeros and, in Danny's hand:

*"He is building his towers out of our neighbourhood."*"""))
def herald(n, de, en):
    S.document(f'herald_{n}', 'note', (f'Greenfield Herald Nr. {n}', f'Greenfield Herald no. {n}'), (de, en), 'greenfield:press')
S.tx('journal.category.press', ('Presse', 'Press'))
herald(1, """
**GREENFIELD HERALD**
*Die Zeitung, die Sie nicht abbestellen können*

**Toter im Hafenbecken: „Badeunfall“**
Die Polizei schließt Fremdverschulden aus. „Er hatte Betonschuhe an, das ist gerade Mode“, sagt Captain Eleanor Hale.

**Whitlock kündigt drei Türme an**
Bauunternehmer Preston Whitlock will Dawson „aufwerten“. Anwohner dürfen zusehen, bis sie ausziehen.

**Wetter:** Smog, später Smog.""", """
**GREENFIELD HERALD**
*The paper you cannot cancel*

**Body in the harbour: "swimming accident"**
Police rule out foul play. "He was wearing concrete shoes, they are in fashion," says Captain Eleanor Hale.

**Whitlock announces three towers**
Developer Preston Whitlock wants to "lift up" Dawson. Residents may watch until they move out.

**Weather:** Smog, later smog.""")
herald(2, """
**GREENFIELD HERALD**

**Bandenkrieg? „Eher Bandenferien“**
Los Cuervos haben mehrere Mitglieder verloren. Die Polizei hat keine Spur und auch keine Lust.

**Captain Hale als „Beamtin des Jahres“ geehrt**
Der Preis wurde gestiftet von Whitlock Development.

**Kleinanzeigen**
Verkaufe Muscle-Car, wurde gestern gestohlen. Käufer holt selbst ab.""", """
**GREENFIELD HERALD**

**Gang war? "More of a gang holiday"**
Los Cuervos have lost several members. Police have no lead and no wish for one.

**Captain Hale named "Officer of the Year"**
The prize was donated by Whitlock Development.

**Classifieds**
Selling muscle car, was stolen yesterday. Buyer collects.""")
herald(3, """
**GREENFIELD HERALD**

**Schießerei in Autowerkstatt: „Kundendienst“**
Anwohner berichten von schwarzen Wagen und schlechten Bewertungen.

**Fahndung**
Captain Hale sucht eine bewaffnete und gefährliche Person. Das Phantombild zeigt einen Hut.

**Meinung**
Warum Greenfield mehr Türme braucht. *Von P. Whitlock, Gastautor und Eigentümer dieser Zeitung.*""", """
**GREENFIELD HERALD**

**Shoot-out at garage: "customer service"**
Residents report black cars and bad reviews.

**Wanted**
Captain Hale is looking for a person, armed and dangerous. The sketch shows a hat.

**Opinion**
Why Greenfield needs more towers. *By P. Whitlock, guest author and owner of this newspaper.*""")
herald(4, """
**GREENFIELD HERALD**

**Hafenkönig tot, Preise für Fliesen steigen**
Viktor Sokolow wurde am Epsilon Pier gefunden. Und ein Stück weiter noch einmal.

**Bank in Dawson ausgeraubt**
Der Pfandleiher von nebenan will nichts gehört haben. „Ich trage links ein Hörgerät“, sagt er und zeigt nach rechts.

**In eigener Sache**
Unser Eigentümer ist auf Geschäftsreise. Er kommt nicht wieder.""", """
**GREENFIELD HERALD**

**Harbour king dead, tile prices rise**
Viktor Sokolov was found at Epsilon Pier. And again a little further on.

**Bank in Dawson robbed**
The pawnbroker next door heard nothing. "I wear a hearing aid on the left," he says and points to the right.

**About us**
Our owner is away on business. He is not coming back.""")

TAPES = [
    ('ensen', [-2493, 69, -2087], ('Ensen Center', 'Ensen Center'), """
„Kassette eins. Läuft das? Es läuft.

Ich steh vor der Halle, in der Papa uns das erste Spiel gezeigt hat. Du hast dein Eis fallen lassen und meins gekriegt. Ich hab das nie vergessen. Ich wollte nur, dass du das weißt.“""", """
"Tape one. Is this on? It's on.

I am outside the arena where Dad took us to our first game. You dropped your ice cream and got mine. I never forgot that. I just wanted you to know."
"""),
    ('stadium', [2718, 69, -671], ('GEU-Stadion', 'GEU stadium'), """
„Kassette zwei. Die Fahrten gehen immer nachts vom Hafen nach Ashfield. Immer ein Van. Immer derselbe Lohn, egal wie weit.

Niemand zahlt dir für kurze Wege so viel, außer dafür, dass du nicht fragst.“""", """
"Tape two. The runs always go at night, from the harbour to Ashfield. Always a van. Always the same pay, however far.

Nobody pays you that much for a short trip unless it is for not asking."
"""),
    ('church', [3584, 72, -234], ('St. Moninne', 'St. Moninne'), """
„Kassette drei. Ich war beichten. Pater Tobias hat zehn Minuten nichts gesagt und dann gefragt, ob ich einen Zeugen brauche oder einen Priester.

Ich hab gesagt: beides. Er hat gesagt: dann komm wieder, wenn du nüchtern bist. Ich *war* nüchtern.“""", """
"Tape three. I went to confession. Father Tobias said nothing for ten minutes and then asked whether I needed a witness or a priest.

I said: both. He said: then come back when you are sober. I *was* sober."
"""),
    ('aquarium', [4052, 72, 1817], ('Pier Aquarium', 'Pier Aquarium'), """
„Kassette vier. Sokolow hat mich zum Essen eingeladen. Er hat Fisch bestellt und mir erklärt, dass jeder Fisch irgendwann an Land kommt.

Ich glaube, das war eine Drohung. Der Fisch war gut.“""", """
"Tape four. Sokolov took me to dinner. He ordered fish and explained to me that every fish comes ashore at some point.

I think that was a threat. The fish was good."
"""),
    ('opera', [-90, 73, -980], ('Opernhaus Greenfield', 'Greenfield Opera House'), """
„Kassette fünf. Whitlock war in der Oper. Hale auch. Loge sieben, nebeneinander, den ganzen Abend.

Ich hab Fotos. Auf dem dritten schläft er. Auf dem vierten zählt sie.“""", """
"Tape five. Whitlock was at the opera. So was Hale. Box seven, side by side, all evening.

I have photos. In the third he is asleep. In the fourth she is counting."
"""),
    ('power', [-2600, 74, 747], ('Kraftwerk Ampeco', 'Ampeco power plant'), """
„Kassette sechs. Ich hab die Polizei angerufen. Die richtige, dachte ich. Hale persönlich. Sie war nett. Sie hat gefragt, wem ich es sonst noch erzählt habe.

Ich hab gesagt: niemandem. Da hat sie gelächelt. Ich hätte ‚allen‘ sagen sollen.“""", """
"Tape six. I called the police. The right ones, I thought. Hale herself. She was kind. She asked who else I had told.

I said: nobody. That was when she smiled. I should have said 'everybody'."
"""),
    ('postal', [4472, 75, -1521], ('Polar-Postamt', 'Polar post office'), """
„Kassette sieben. Falls Rosa das hört: Die Werkstatt gehört zur Hälfte dir. Steht im Vertrag, Seite vier. Die liest du nie.

Und das mit dem Kaffee tut mir leid. Ich weiß, dass er schlecht war. Ich hab ihn gemocht, weil du ihn gemacht hast.“""", """
"Tape seven. If Rosa hears this: half of the garage is yours. It is in the contract, page four. You never read that one.

And I am sorry about the coffee. I know it was bad. I liked it because you made it."
"""),
    ('shrine', [1279, 75, 30], ('Araya-Schrein', 'Araya Shrine'), """
„Kassette acht. Die letzte.

Wenn ich verschwinde, dann war es nicht der Fluss und nicht der Alkohol. Es waren drei Leute, die sich gegenseitig nicht trauen. Das ist ihr Fehler. Zieh an einem, dann fallen alle.

Und dann fahr nach Hause. Ich mein das ernst. Fahr einfach mal nach Hause.“""", """
"Tape eight. The last one.

If I disappear, it was not the river and it was not the drink. It was three people who do not trust each other. That is their mistake. Pull at one and they all come down.

And then drive home. I mean it. Just drive home for once."
"""),
]
for i, (id, where, name, de, en) in enumerate(TAPES, 1):
    S.document(f'tape_{i}', 'note', (f'Kassette {i}', f'Tape {i}'), (de, en), 'greenfield:tapes')
S.tx('journal.category.tapes', ('Dannys Kassetten', "Danny's tapes"))

# ---------------------------------------------------------------- codex

S.codex('danny', 'characters', ('Danny', 'Danny'), (None, ("""
Dein Bruder. Fuhr alles, was vier Räder hatte, und reparierte, was danach übrig war. Vor drei Wochen aus dem Hafenbecken gezogen.""", """
Your brother. Drove anything on four wheels and mended what was left of it. Pulled out of the harbour three weeks ago.""")),
        (('Der Zeuge', 'The witness'), ("""
Danny wollte aussagen. Er hatte Fotos, Kassetten und eine Polizistin, der er vertraute. Eins davon war zu viel.""", """
Danny was going to testify. He had photos, tapes and a policewoman he trusted. One of them too many.""")))
S.codex('rosa', 'characters', ('Rosa Delgado', 'Rosa Delgado'), (None, ("""
Meisterin bei Rimpleys Auto Repair und Dannys beste Freundin. Kann einen Motor am Husten erkennen und einen Lügner am Händedruck.""", """
Runs Rimpleys Auto Repair and was Danny's best friend. Knows an engine by its cough and a liar by his handshake.""")))
S.codex('mack', 'characters', ('Onkel Mack', 'Uncle Mack'), (None, ("""
Mack Brannigan, Pfandleiher in Dawson. Niemandes Onkel. Kennt jeden, schuldet keinem etwas, mit einer Ausnahme.""", """
Mack Brannigan, pawnbroker in Dawson. Nobody's uncle. Knows everyone and owes no one, with one exception.""")),
        (('Dreißig Jahre', 'Thirty years'), ("""
So lange hat Mack die Bank gegenüber studiert. Er behauptet, es sei ein Hobby gewesen. Wie Vögel beobachten, nur mit Schichtplänen.""", """
That is how long Mack studied the bank next door. He claims it was a hobby. Like bird watching, but with shift plans.""")))
S.codex('chispa', 'characters', ('Luis „Chispa“ Ortega', 'Luis "Chispa" Ortega'), (None, ("""
Lackierer, Rennfahrer und Optimist bei Los Llanos Customs. „Chispa“ heißt Funke. Die Feuerwehr weiß, warum.""", """
Painter, racer and optimist at Los Llanos Customs. "Chispa" means spark. The fire department knows why.""")))
S.codex('yuki', 'characters', ('Yuki Tanabe', 'Yuki Tanabe'), (None, ("""
Informatikstudentin im neunten von sechs Semestern. Wohnt praktisch in der GEU-Bibliothek. Danny hat ihr das Auto umsonst repariert; sie vergisst nichts, sie macht Backups.""", """
Computer science student in year five of three. More or less lives in the GEU library. Danny fixed her car for free; she never forgets, she makes backups.""")))
S.codex('viktor', 'characters', ('Viktor Sokolow', 'Viktor Sokolov'), (None, ("""
Der Hafen gehört ihm, auch wenn das in keinem Vertrag steht. Isst gern Fisch, redet gern über Fisch.""", """
The harbour is his, though no contract says so. Likes to eat fish, likes to talk about fish.""")))
S.codex('hale', 'characters', ('Captain Eleanor Hale', 'Captain Eleanor Hale'), (None, ("""
Leitet die Polizei in Palma. Beamtin des Jahres. Dannys Vertraute.""", """
Runs the police in Palma. Officer of the Year. Danny's confidante.""")),
        (('Posten E.H.', 'Item E.H.'), ("""
Sechzigtausend im Monat für Ruhe. Danny war laut.""", """
Sixty thousand a month for quiet. Danny was loud.""")))
S.codex('whitlock', 'characters', ('Preston Whitlock', 'Preston Whitlock'), (None, ("""
Whitlock Development. Baut Türme, besitzt die Zeitung, wäscht das Geld des Hafens zu Beton. War nie im Hafen. Wegen der Schuhe.""", """
Whitlock Development. Builds towers, owns the newspaper, washes harbour money into concrete. Has never been to the harbour. The shoes.""")))
S.codex('cuervos', 'lore', ('Los Cuervos', 'Los Cuervos'), (None, ("""
Straßenbande aus Los Llanos. Schwarze Westen, rote Tücher, wenig Geduld. Treiben für den Hafen Geld ein.""", """
Street gang from Los Llanos. Black vests, red scarves, little patience. They collect money for the harbour.""")))
S.codex('pier_kings', 'lore', ('Pier Kings', 'Pier Kings'), (None, ("""
Halten den Rockwell Pier. Lagern, was der Hafen nicht im Hafen haben will.""", """
They hold Rockwell Pier. They store what the harbour does not want in the harbour.""")))

# ---------------------------------------------------------------- the city's jobs app

MAIN = 0

# ---------------------------------------------------------------- act one

S.put('scenes', 'arrival', {
    'letterbox': True, 'skippable': True,
    'shots': [
        {'anchor': 'player', 'camera': {'from': [0, 26, -30], 'to': [4, 15, -18], 'duration': 6, 'above_ground': 3},
         'during': [{'at': 0.8, 'title': {'text': S.tx('scene.arrival.city', ('GREENFIELD', 'GREENFIELD')), 'subtitle': S.tx('scene.arrival.place', ('Greenfield International, Terminal 3', 'Greenfield International, Terminal 3'))}},
                    {'at': 3.6, 'line': {'speaker': S.names['danny'], 'text': S.tx('scene.arrival.l0', ('„Hey, ich bin’s. Komm mal wieder nach Hause. Ich hab da was Größeres.“', '"Hey, it\'s me. Come home some time. I am on to something bigger."')), 'duration': 4}}]},
        {'anchor': 'player', 'transition': 'fade', 'camera': {'from': [-7, 5, 9], 'to': [-3, 2.2, 5], 'duration': 6.5, 'look': 'player', 'above_ground': 1},
         'during': [{'at': 0.6, 'line': {'text': S.tx('scene.arrival.l1', ('Das war die letzte Nachricht. Drei Wochen später zogen sie ihn aus dem Hafen.', 'That was the last message. Three weeks later they pulled him out of the harbour.')), 'duration': 5.2}}]},
    ],
})

S.mission('m01', ('Ankunft', 'Touchdown'),
          ('Nach Jahren zurück in Greenfield. Danny ist tot, „Badeunfall“, sagt die Polizei. Rosa wartet in seiner Werkstatt.',
           'Back in Greenfield after years. Danny is dead, a "swimming accident", the police say. Rosa is waiting at his garage.'),
          ('Dannys Werkstatt steht noch. Rosa auch.', "Danny's garage is still standing. So is Rosa."), [
    take(('Steig in Dannys alten Wagen', "Get into Danny's old car"), 'compact', [3377, 78, -1680], -90, ("Dannys Wagen", "Danny's car"),
         enter=[{'type': 'play_scene', 'scene': rid('arrival')}, cmd('time set day')],
         log=('Rosa hat dir Dannys alten Nimble an den Flughafen gestellt.', "Rosa left Danny's old Nimble at the airport for you.")),
    drive(('Fahr zu Rimpleys Auto Repair', 'Drive to Rimpleys Auto Repair'), 'garage', ('Rimpleys Auto Repair', 'Rimpleys Auto Repair'), 26, t='car', call=[
        ('rosa', 'Du bist wirklich gekommen. Ich war mir nicht sicher, ob du das liest.', 'You really came. I was not sure you would read that.'),
        ('me', 'Ich lese immer. Ich antworte nur nicht.', 'I always read. I just do not answer.'),
        ('rosa', 'Der Schlüssel steckt. Der dritte Gang nicht. Komm zur Werkstatt in Dawson.', 'The key is in. Third gear is not. Come to the garage in Dawson.'),
        ('rosa', 'Und fahr vorsichtig. Die Polizei hier sieht alles, was sie sehen will.', 'And drive carefully. The police here see everything they want to see.')],
        enter=[tip('drive', ('W, A, S, D fahren, Leertaste ist die Handbremse. Aussteigen:', 'W, A, S, D drive, space is the handbrake. Get out:'), 'key.streetlife.car')]),
    talk('rosa', ('Sprich mit Rosa', 'Talk to Rosa'), [
        ('rosa', 'Da bist du ja. Du siehst aus wie er. Nur ausgeschlafen.', 'There you are. You look like him. Only rested.'),
        ('me', 'Badeunfall, Rosa? Danny konnte nicht mal schwimmen.', 'A swimming accident, Rosa? Danny could not even swim.'),
        ('rosa', 'Eben. Er ist seit seinem zehnten Lebensjahr nicht tiefer als bis zum Knie ins Wasser gegangen.', 'Exactly. He had not been in deeper than his knees since he was ten.'),
        ('rosa', 'Die Polizei hat den Fall in einem Tag geschlossen. Für einen Strafzettel brauchen sie drei.', 'The police closed the case in a day. A parking ticket takes them three.'),
        ('?', [('Wer hatte etwas gegen ihn?', 'Who had it in for him?', [
                    ('rosa', 'Zuletzt? Er selbst. Er hat nachts Wagen gefahren und tagsüber nicht mehr gelacht.', 'Lately? He did. He drove cars at night and stopped laughing by day.')]),
               ('Was kann ich tun?', 'What can I do?', [
                    ('rosa', 'Erst mal da sein. Das wäre neu.', 'Be here, for a start. That would be new.')])]),
        ('rosa', 'Er liegt auf dem Rockwell-Friedhof. Pater Tobias hat etwas für dich. Er wollte es nur dir geben.', 'He is buried at Rockwell Cemetery. Father Tobias has something for you. He would only give it to you.'),
        ('rosa', 'Der Wagen gehört dir. Ruf mich an, dann bringt ihn der Mechaniker. Und die Werkstatt steht dir offen.', 'The car is yours. Call and the mechanic brings it round. And the garage is open to you.')],
         log=('Rosa sieht müde aus. Die Werkstatt auch.', 'Rosa looks tired. So does the garage.')),
], start=custom('arrived'), difficulty=1, pay=200, checkpoint=0, retry='start', extra=[own('compact'), S.learn('danny'), S.learn('rosa'),
    tip('phone', ('Karte, Taxi, deine Autos, Aufträge und dein Anwalt: alles im Handy.', 'Map, taxi, your cars, jobs and your lawyer: all on the phone.'), 'key.streetlife.phone')],
    first=[title('act1', ('Erster Akt', 'Act One'), ('Heimkehr', 'Homecoming')), doc('herald_1')])

S.mission('m02', ('Letzte Ehre', 'Last Respects'),
          ('Danny liegt auf dem Rockwell-Friedhof. Pater Tobias hat etwas für dich aufgehoben.', 'Danny is buried at Rockwell Cemetery. Father Tobias kept something for you.'),
          ('Die Cuervos haben auf dich gewartet. Danny hat damit gerechnet.', 'The Cuervos were waiting for you. Danny expected that.'), [
    talk('priest', ('Sprich mit Pater Tobias am Rockwell-Friedhof', 'Talk to Father Tobias at Rockwell Cemetery'), [
        ('priest', 'Du musst {player} sein. Dein Bruder hat oft von dir gesprochen. Meistens fluchend.', 'You must be {player}. Your brother spoke of you often. Mostly swearing.'),
        ('me', 'Klingt nach ihm.', 'Sounds like him.'),
        ('priest', 'Er kam jede Woche. Zuletzt jeden Tag. Er gab mir diesen Brief und sagte: „Nur falls.“', 'He came every week. Lately every day. He gave me this letter and said: "Just in case."'),
        ('priest', 'Und das hier. Eine Kirche ist kein guter Ort für eine Pistole. Aber ein Friedhof ist ein schlechter Ort ohne.', 'And this. A church is no good place for a pistol. But a graveyard is a bad place without one.'),
        ('me', 'Pater?', 'Father?'),
        ('priest', 'Hinter dir stehen seit zehn Minuten drei junge Männer und beten nicht.', 'There have been three young men behind you for ten minutes, and they are not praying.')],
         actions=[gun('glock_17'), ammo('9mm', 60), doc('danny_letter')],
         log=('Rosa sagt, der Pater wollte es nur dir geben.', 'Rosa says the Father would only give it to you.')),
    fight(('Schalte die Cuervos aus', 'Take out the Cuervos'), [([3401, 75, 838], 3, '-,-,glock_17', 'gang_1,gang_2', 7)], ('Cuervos', 'Cuervos'), call=['shout',
        ('voice', 'Hey! Du hast Dannys Nase. Lass mal sehen, ob sie auch so leicht bricht!', "Hey! You've got Danny's nose. Let's see if it breaks as easily!")],
        enter=[S.learn('cuervos'), tip('gun', ('Linke Maustaste schießt, rechte zielt, R lädt nach.', 'Left mouse button shoots, right one aims, R reloads.'))],
        log=('Drei Männer mit roten Tüchern. Blumen haben sie keine dabei.', 'Three men with red scarves. They did not bring flowers.')),
    read(('Lies Dannys Brief', "Read Danny's letter"), 'danny_letter', log=('Dannys Brief steckt in deiner Tasche. Rechtsklick zum Lesen.', "Danny's letter is in your pocket. Right-click to read it.")),
], after='m01', difficulty=1, pay=300, retry='cemetery')

S.mission('m03', ('Alte Schulden', 'Old Debts'),
          ('Danny schickt dich zu Mack Brannigan, Pfandleiher in Dawson. Er schuldet ihm etwas.', 'Danny sends you to Mack Brannigan, pawnbroker in Dawson. He owes him.'),
          ('Mack hat bezahlt und redet jetzt. Der Hafen, sagt er. Es ist immer der Hafen.', 'Mack got his money and now he talks. The harbour, he says. It is always the harbour.'), [
    talk('mack', ('Besuch Onkel Mack bei Blue Dot Pawn', 'Visit Uncle Mack at Blue Dot Pawn'), [
        ('mack', 'Wir kaufen keine Uhren mehr. Alle haben Uhren, keiner hat Zeit.', 'We do not buy watches any more. Everyone has a watch, nobody has time.'),
        ('me', 'Danny schickt mich.', 'Danny sent me.'),
        ('mack', '… Du bist {player}. Mist. Dann ist das heute kein guter Tag, um tot zu spielen.', "... You're {player}. Damn. So today is no good day to play dead."),
        ('?', [('Du schuldest ihm etwas.', 'You owe him.', [('mack', 'Ich schulde ihm die Wahrheit. Die ist teuer, und ich bin gerade pleite.', 'I owe him the truth. It is expensive, and I happen to be broke.')]),
               ('Wer hat ihn umgebracht?', 'Who killed him?', [('mack', 'Langsam. Wer in diesem Laden so laut fragt, bekommt die Antwort durchs Schaufenster.', 'Easy. Ask that loudly in here and the answer comes through the window.')])]),
        ('mack', 'Die Cuervos haben mir gestern die Kasse geleert. Vier Mann, sie sitzen auf dem Parkplatz vor Pinkys Pawn und zählen MEIN Geld.', 'The Cuervos emptied my till yesterday. Four of them, sitting in the lot at Pinkys Pawn counting MY money.'),
        ('mack', 'Hol es zurück, dann reden wir. Hier sind sechshundert. Kauf dir bei Guns Galore etwas Ordentliches. Zwei Straßen weiter.', 'Bring it back and we talk. Here is six hundred. Get yourself something decent at Guns Galore. Two streets down.')],
         actions=[pay(600)], log=('Dannys Brief: „Er schuldet mir etwas, und er hasst es, Schulden zu haben.“', 'Danny\'s letter: "He owes me, and he hates owing."')),
    buy(('Kauf etwas bei Guns Galore', 'Buy something at Guns Galore'), 'guns', 'guns_galore', ('Guns Galore', 'Guns Galore'), log=('Mack zahlt. Das kommt nicht oft vor.', 'Mack is paying. That does not happen often.'),
        hints=[('Rechtsklick auf den Verkäufer öffnet den Laden. Munition gibt es dort auch.', 'Right-click the clerk to open the shop. There is ammo as well.')]),
    fight(('Hol Macks Geld bei Pinkys Pawn', "Get Mack's money at Pinkys Pawn"), [([3746, 73, -245], 4, 'glock_17,-,uzi,glock_17', 'gang_1,gang_2', 8)], ('Pinkys Pawn', 'Pinkys Pawn'), call=[
        ('mack', 'Parkplatz vor Pinkys. Und {player}? Zerschieß mir nicht die Scheine.', "The lot at Pinkys. And {player}? Don't shoot holes in the notes.")]),
    talk('mack', ('Bring Mack sein Geld', 'Take Mack his money'), [
        ('mack', 'Alles da. Sogar mehr. Das ist fast unheimlich.', 'All there. More, even. That is almost creepy.'),
        ('mack', 'Also gut. Danny fuhr für den Hafen. Für Viktor Sokolow. Nachts, Vans, keine Fragen.', 'All right. Danny drove for the harbour. For Viktor Sokolov. At night, vans, no questions.'),
        ('me', 'Und dann hat er gefragt.', 'And then he asked.'),
        ('mack', 'Dann hat er gefragt. Die Cuervos sind nur die Laufburschen. An Sokolow kommst du nicht heran, solange du ein Niemand bist.', 'Then he asked. The Cuervos are only errand boys. You will not get near Sokolov while you are a nobody.'),
        ('mack', 'Geh zu Chispa, Los Llanos Customs. Er sucht jemanden, der fahren kann. Danny war sein bester Mann.', 'Go and see Chispa, Los Llanos Customs. He needs somebody who can drive. Danny was his best man.')],
         actions=[S.learn('mack')]),
], after='m02', difficulty=2, pay=900, retry='blue_dot_pawn')

S.mission('m04', ('Blechschaden', 'Bodywork'),
          ('Chispa von Los Llanos Customs braucht einen Fahrer. Und ein bestimmtes Auto.', 'Chispa of Los Llanos Customs needs a driver. And one particular car.'),
          ('Der Vandal steht in Chispas Werkstatt und sieht schon nicht mehr nach sich selbst aus.', "The Vandal is in Chispa's shop and no longer looks like itself."), [
    talk('chispa', ('Triff Chispa bei Los Llanos Customs', 'Meet Chispa at Los Llanos Customs'), [
        ('chispa', 'Dannys Blut! Mann, komm her. Nein, nicht an die Tür lehnen, die ist frisch.', "Danny's blood! Man, come here. No, not against the door, it's fresh."),
        ('chispa', 'Tut mir leid wegen ihm. Er ist gefahren, als würde ihm die Straße Geld schulden.', 'I am sorry about him. He drove like the road owed him money.'),
        ('me', 'Mack sagt, du hast Arbeit.', 'Mack says you have work.'),
        ('chispa', 'Am Sundrop Motel steht ein Vandal 70. Schwarz, laut, wunderschön. Gehört einem Cuervo, der seine Rechnung nicht zahlt.', 'There is a Vandal 70 at the Sundrop Motel. Black, loud, beautiful. Belongs to a Cuervo who does not pay his bill.'),
        ('chispa', 'Bring ihn her. Aber ohne die Blauen im Schlepptau. Ich hab Lack, keine Zellen.', 'Bring it here. But not with the blues in tow. I have paint, not cells.')]),
    take(('Stiehl den Vandal am Sundrop Motel', 'Steal the Vandal at the Sundrop Motel'), 'muscle', [4545, 76, 1102], 0, ('Vandal 70', 'Vandal 70'), goal=[4396, 67, 482], radius=10,
         log=('Ein Vandal 70. Chispa hat beim Beschreiben feuchte Augen bekommen.', 'A Vandal 70. Chispa got misty-eyed describing it.')),
    lose_cops(2, t='car', call=[('chispa', 'Äh. Hatte ich erwähnt, dass der Wagen eine Alarmanlage hat? Direkt zur Wache?', 'Uh. Did I mention the car has an alarm? Straight to the station?')]),
    bring(('Bring den Vandal zu Los Llanos Customs', 'Take the Vandal to Los Llanos Customs'), [4396, 67, 482], ('Los Llanos Customs', 'Los Llanos Customs'),
          hints=[('Halte auf dem Hof an. Der Wagen muss stehen.', 'Stop in the yard. The car has to stand still.')]),
], after='m03', difficulty=2, pay=1500, retry='ll_customs', extra=[S.learn('chispa')])

S.mission('m05', ('Vollgas', 'Full Throttle'),
          ('Chispa will wissen, ob du so fährst wie Danny. Halb Palma schaut zu.', 'Chispa wants to know whether you drive like Danny. Half of Palma is watching.'),
          ('Dein Name fällt jetzt an den richtigen Tankstellen.', 'Your name now comes up at the right petrol stations.'), [
    talk('chispa', ('Sprich mit Chispa', 'Talk to Chispa'), [
        ('chispa', 'Du hast mir einen Vandal gebracht. Dafür fährst du heute meinen Serpente.', 'You brought me a Vandal. For that you drive my Serpente today.'),
        ('chispa', 'Palma-Runde. Danny hielt den Rekord. Die Leute vom Pier wetten. Und Leute vom Pier kennen Leute vom Hafen.', 'The Palma lap. Danny held the record. The pier crowd bets on it. And the pier crowd knows the harbour crowd.'),
        ('me', 'Und wenn ich verliere?', 'And if I lose?'),
        ('chispa', 'Dann bist du nur irgendwer mit seiner Nase. Los!', 'Then you are just somebody with his nose. Go!')]),
    take(('Steig in den Serpente GT', 'Get into the Serpente GT'), 'sports', [4396, 67, 482], 90, ('Serpente GT', 'Serpente GT')),
    *race(('Fahr durch die Kontrollpunkte', 'Drive through the checkpoints'), [[4918, 72, 656], [5170, 72, 656], [5170, 72, 936], [4918, 72, 936], [4918, 72, 656], [4396, 67, 482]], 300, ('Kontrollpunkt', 'Checkpoint'),
          start_call=[('chispa', 'Fünf Minuten für alles! Palma-Runde, dann zurück zu mir!', 'Five minutes for the lot! The Palma lap, then back to me!')]),
], after='m04', difficulty=2, pay=2500, retry='ll_customs', extra=[own('muscle'), {'type': 'wait', 'seconds': 4}, *S.call('m05/after', [
    ('chispa', 'DREI SEKUNDEN unter Danny! Er würde kotzen vor Stolz! Der Vandal gehört dir, frisch lackiert.', 'THREE SECONDS under Danny! He would be sick with pride! The Vandal is yours, fresh paint.'),
    ('mack', 'Mack hier. Du bist jetzt jemand. Komm vorbei.', 'Mack here. You are somebody now. Come by.')])])

# ---------------------------------------------------------------- act two

S.mission('m06', ('Rockwell Pier', 'Rockwell Pier'),
          ('Die Pier Kings lagern für Sokolow. Wer ihnen weh tut, tut dem Hafen weh.', 'The Pier Kings store for Sokolov. Hurt them and you hurt the harbour.'),
          ('Der Pier ist still. In der Kasse lag ein USB-Stick, der niemandem gehören will.', 'The pier is quiet. In the till was a USB stick that nobody wants to own.'), [
    talk('mack', ('Sprich mit Mack', 'Talk to Mack'), [
        ('mack', 'Rockwell Pier. Zuckerwatte, Riesenrad, und hinter den Buden die Pier Kings.', 'Rockwell Pier. Candy floss, a Ferris wheel, and the Pier Kings behind the stalls.'),
        ('mack', 'Sie lagern Sokolows Ware zwischen den Teddybären. Danny hat dort abgeholt.', "They keep Sokolov's goods between the teddy bears. That is where Danny picked up."),
        ('me', 'Was für Ware?', 'What goods?'),
        ('mack', 'Das ist die Frage, für die er baden gegangen ist. Räum auf und schau in die Kasse. Nimm Munition mit. Und Kleingeld, falls du Zuckerwatte willst.', 'That is the question he went swimming for. Clear them out and look in the till. Take ammo. And change, if you want candy floss.')],
         actions=[S.learn('pier_kings')]),
    fight(('Räum den Rockwell Pier auf', 'Clear Rockwell Pier'), [([4044, 71, 1612], 4, 'uzi,glock_17,-', 'pier_1,pier_2', 9), ([4052, 72, 1650], 4, 'm870,uzi,glock_17', 'pier_1,pier_2', 9)], ('Pier Kings', 'Pier Kings'),
          log=('Auf dem Pier riecht es nach Zucker und Ärger.', 'The pier smells of sugar and trouble.')),
    hold(('Durchsuch das Lager', 'Search the store'), [4044, 71, 1612], 10, 12, 'search', ('Lager der Pier Kings', "Pier Kings' store")),
    lose_cops(2, call=[('voice', 'Nicht auflegen. Der Stick in deiner Hand ist verschlüsselt. Ich kann den lesen. Du nicht.', 'Do not hang up. The stick in your hand is encrypted. I can read it. You cannot.'),
                       ('me', 'Wer ist da?', 'Who is this?'),
                       ('voice', 'Jemand mit einer Pierkamera und guten Augen. GEU-Bibliothek. Sei leise.', 'Somebody with a pier camera and good eyes. GEU library. Be quiet.')],
              enter=[give('streetlife:usb_stick')]),
], after='m05', difficulty=3, pay=3000, retry='rockwell_pier', first=[title('act2', ('Zweiter Akt', 'Act Two'), ('Schmutziges Wasser', 'Dirty Water')), doc('herald_2')])

S.mission('m07', ('Nachtschicht', 'Night Shift'),
          ('Der Stick listet Fahrten. Eine davon ist heute: ein Van beim Epicenter in Los Llanos.', 'The stick lists runs. One of them is today: a van at the Epicenter in Los Llanos.'),
          ('Im Van lagen Waffen mit Siegeln der Asservatenkammer. Polizeisiegeln.', 'The van held guns with seals from the evidence room. Police seals.'), [
    talk('yuki', ('Triff die Unbekannte in der GEU-Bibliothek', 'Meet the stranger at the GEU library'), [
        ('yuki', 'Du bist laut gelaufen. Setz dich. Ich bin Yuki.', 'You walk loudly. Sit down. I am Yuki.'),
        ('me', 'Du hast mich beobachtet.', 'You were watching me.'),
        ('yuki', 'Ich beobachte alle. Bei dir hab ich angerufen. Danny hat mein Auto repariert und nie eine Rechnung geschrieben.', 'I watch everyone. You, I called. Danny fixed my car and never wrote a bill.'),
        ('yuki', 'So. Stick rein … oh, süß. Passwort „fisch123“.', 'So. Stick in ... oh, cute. Password "fish123".'),
        ('yuki', 'Das sind Fahrpläne. Vans, Uhrzeiten, Kennzeichen. Der nächste steht am Epicenter in Los Llanos. Bewacht.', 'These are schedules. Vans, times, plates. The next one is at the Epicenter in Los Llanos. Guarded.'),
        ('me', 'Dann fahr ich ihn heute.', 'Then I am driving it today.')],
         actions=[S.learn('yuki')]),
    fight(('Schalte die Wachen am Epicenter aus', 'Take out the guards at the Epicenter'), [([4219, 68, 390], 5, 'uzi,hk_mp5a5,glock_17', 'syndicate_1,syndicate_2', 8)], ('Epicenter', 'Epicenter'),
          log=('Lagerhof hinter dem Epicenter. Fünf Männer, die nicht wie Lageristen stehen.', 'Yard behind the Epicenter. Five men who do not stand like warehouse staff.')),
    take(('Nimm den Van', 'Take the van'), 'van', [4219, 68, 390], 0, ('Van', 'Van'), goal='garage', radius=14),
    lose_cops(2, t='car', call=[('yuki', 'Polizeifunk. Sie suchen den Van. Aber nicht „gestohlen“. Sie sagen „unsere Lieferung“.', 'Police radio. They are looking for the van. But not "stolen". They say "our delivery".')]),
    bring(('Bring den Van zur Werkstatt', 'Take the van to the garage'), 'garage', ('Rimpleys Auto Repair', 'Rimpleys Auto Repair')),
    talk('rosa', ('Öffne den Van mit Rosa', 'Open the van with Rosa'), [
        ('rosa', 'Stemmeisen. Danke. Und … oh.', 'Crowbar. Thanks. And ... oh.'),
        ('me', 'Waffen.', 'Guns.'),
        ('rosa', 'Schau auf die Siegel. „GFPD Asservatenkammer“. Die Polizei nimmt sie den einen weg und verkauft sie den anderen.', 'Look at the seals. "GFPD evidence room". The police take them from one lot and sell them to the other.'),
        ('rosa', 'Danny hat das gefunden. Und dann hat er die Polizei gerufen. Weil er anständig war, der Idiot.', 'Danny found this. And then he called the police. Because he was decent, the idiot.'),
        ('?', [('Eine Kiste behalten wir.', 'We keep one crate.', [('rosa', 'Eine. Der Rest geht in den Schredder.', 'One. The rest goes in the shredder.')], [gun('hk_mp5a5'), ammo('9mm', 120)]),
               ('Alles in den Schredder.', 'All of it in the shredder.', [('rosa', 'Du bist ihm wirklich ähnlich. Hier, das war in der Fahrerkabine.', 'You really are like him. Here, this was in the cab.')], [pay(1500)])])]),
], after='m06', difficulty=3, pay=3500, retry='geu_library')

S.mission('m08', ('Kabelsalat', 'Crossed Wires'),
          ('Wen hat Danny bei der Polizei angerufen? Yuki kann es herausfinden, wenn du nah genug an ihren Funkmast kommst.', 'Who did Danny call at the police? Yuki can find out if you get close enough to their radio mast.'),
          ('Dannys Anruf ging an Captain Eleanor Hale. Zwei Tage später war er tot.', "Danny's call went to Captain Eleanor Hale. Two days later he was dead."), [
    talk('yuki', ('Sprich mit Yuki', 'Talk to Yuki'), [
        ('yuki', 'Die Polizei speichert jeden Anruf. Bei der Highway Patrol in Los Llanos steht der Mast.', 'The police store every call. The mast is at the Highway Patrol in Los Llanos.'),
        ('yuki', 'Nimm das. Sieht aus wie ein Handy. Ist auch eins, nur unhöflicher.', 'Take this. It looks like a phone. It is one, only ruder.'),
        ('me', 'Und ich stell mich einfach vor die Wache?', 'And I just stand outside the station?'),
        ('yuki', 'Fünfundvierzig Sekunden. Tu so, als ob du dich beschweren willst. Dann schaut dich garantiert keiner an.', 'Forty-five seconds. Pretend you want to file a complaint. Then nobody will look at you, guaranteed.')]),
    hold(('Bleib in der Nähe des Funkmasts', 'Stay near the radio mast'), [3008, 72, -452], 16, 45, 'tap', ('Highway Patrol', 'Highway Patrol'),
         log=('Vor der Wache der Highway Patrol. Einfach nur dastehen.', 'Outside the Highway Patrol station. Just stand there.')),
    lose_cops(3, call=[('yuki', 'Hab ihn! Dannys Anruf! Und sie haben … dich. Lauf.', "Got it! Danny's call! And they have got ... you. Run.")]),
    talk('yuki', ('Hör dir den Mitschnitt an', 'Listen to the recording'), [
        ('yuki', 'Bereit? Das ist er.', 'Ready? This is him.'),
        ('danny', '„Captain Hale? Ich will aussagen. Ich hab Namen. Ich hab Fotos.“', '"Captain Hale? I want to testify. I have names. I have photos."'),
        ('hale', '„Guter Junge. Wem haben Sie es noch erzählt?“', '"Good man. Who else have you told?"'),
        ('danny', '„Niemandem.“', '"Nobody."'),
        ('hale', '„Dann belassen wir es dabei.“', '"Then let us keep it that way."'),
        ('me', '…', '...'),
        ('yuki', 'Vielleicht ist sie sauber. Vielleicht hat jemand mitgehört. Wir brauchen das Geld. Dem Geld ist es egal, wer nett klingt.', 'Maybe she is clean. Maybe somebody was listening. We need the money trail. Money does not care who sounds kind.')],
         actions=[S.learn('hale')]),
], after='m07', difficulty=2, pay=3000, retry='highway_patrol')

S.mission('m09', ('Der Buchhalter', 'The Accountant'),
          ('Elias Krantz führt Sokolows Bücher. Donnerstags sitzt er im Club Owenza. Heute ist Donnerstag.', "Elias Krantz keeps Sokolov's books. On Thursdays he sits in Club Owenza. Today is Thursday."),
          ('Das Kassenbuch nennt Sokolow, eine Firma W.D. und „Capt. E.H.“.', 'The ledger names Sokolov, a company W.D. and "Capt. E.H.".'), [
    talk('mack', ('Frag Mack nach Sokolows Buchhalter', "Ask Mack about Sokolov's accountant"), [
        ('mack', 'Krantz. Kleiner Mann, große Limousine. Hat ein Kassenbuch aus Papier, weil er Computern nicht traut.', 'Krantz. Small man, big limousine. Keeps a paper ledger because he does not trust computers.'),
        ('mack', 'Donnerstags Club Owenza in Rockwell. Er tanzt. Frag nicht.', 'Thursdays, Club Owenza in Rockwell. He dances. Do not ask.'),
        ('me', 'Ich will nur sein Buch.', 'I only want his book.'),
        ('mack', 'Das schläft unter seinem Kopfkissen. Und das Kopfkissen fährt mit.', 'It sleeps under his pillow. And the pillow rides along.')]),
    fight(('Schalte Krantz’ Leibwächter am Club Owenza aus', "Take out Krantz's guards at Club Owenza"), [([3940, 71, 1554], 5, 'deagle,hk_mp5a5,ump45', 'guard,syndicate_1', 7)], ('Club Owenza', 'Club Owenza'),
          log=('Der Türsteher steht nicht auf der Liste.', 'The bouncer is not on the list.')),
    chase(('Stopp Krantz’ Limousine in Palma', "Stop Krantz's limousine in Palma"), 'limo', 'palma', 'uzi', ('Krantz’ Limousine', "Krantz's limousine"), call=[
        ('yuki', 'Er ist hinten raus! Limousine, Richtung Palma. Er dreht dort seine Runden, wenn er nervös ist.', 'He went out the back! Limousine, towards Palma. He drives laps there when he is nervous.')],
        enter=[pay(400)]),
    read(('Lies das Kassenbuch', 'Read the ledger'), 'ledger', enter=[doc('ledger'), give('streetlife:ledger')], log=('Das Kassenbuch ist angesengt, aber lesbar.', 'The ledger is singed but legible.')),
], after='m08', difficulty=3, pay=4500, retry='rockwell_pier', extra=[S.learn('viktor'), S.learn('hale', 1)])

S.mission('m10', ('Bulle und Bär', 'Bull and Bear'),
          ('Captain Hale hat angerufen. Sie will das Kassenbuch und verspricht dafür Gerechtigkeit.', 'Captain Hale called. She wants the ledger and promises justice for it.'),
          ('Hale hat dich in eine Falle geschickt. Danny auch.', 'Hale sent you into a trap. Danny too.'), [
    talk('hale', ('Triff Captain Hale beim Palma Police Department', 'Meet Captain Hale at the Palma Police Department'), [
        ('hale', 'Mein Beileid wegen Ihres Bruders. Er war mein Zeuge.', 'My condolences for your brother. He was my witness.'),
        ('?', [('Sie haben ihn nicht beschützt.', 'You did not protect him.', [('hale', 'Nein. Damit lebe ich. Andere leben besser damit, als sie sollten.', 'No. I live with that. Others live with it better than they should.')]),
               ('Im Buch steht „E.H.“.', 'The book says "E.H.".', [('hale', 'Edgar Holm. Hafenmeister. Seit Mai auf den Bahamas. Glauben Sie, ich ließe mich mit Initialen bezahlen?', 'Edgar Holm. Harbour master. In the Bahamas since May. Do you think I would let myself be paid under initials?')])]),
        ('hale', 'Ich habe ein sicheres Haus. Golfclub Sonora, hinten auf dem Parkplatz wartet mein Team. Bringen Sie das Kassenbuch mit.', 'I have a safe house. Sonora Golf Club, my team is waiting at the back of the lot. Bring the ledger.'),
        ('me', 'Und dann?', 'And then?'),
        ('hale', 'Dann ist es vorbei. Versprochen.', 'Then it is over. I promise.')]),
    drive(('Fahr zum Sonora Golf Club', 'Drive to the Sonora Golf Club'), 'golf_club', ('Sonora Golf Club', 'Sonora Golf Club'), 24, call=[
        ('yuki', '{player}, ich hab nachgesehen. Einen Edgar Holm gibt es nicht. Gab es nie.', '{player}, I looked it up. There is no Edgar Holm. There never was.')]),
    fight(('Überleb die Falle', 'Survive the trap'), [([4860, 70, -100], 5, 'glock_17,m870,hk_mp5a5', 'cop_1,cop_2', 10, None, 'cop')], ('Hales Team', "Hale's team"), call=['shout',
        ('hale', 'Nur Geschäft. Ihr Bruder hat auch so geschaut.', 'Just business. Your brother had that same look.')]),
    lose_cops(3, call=[('hale', 'An alle Einheiten: Polizistenmörder, bewaffnet, Golfclub Sonora. Schießen Sie zuerst.', 'All units: cop killer, armed, Sonora Golf Club. Shoot first.')]),
], after='m09', difficulty=4, pay=2000, retry='palma_police', extra=[{'type': 'wait', 'seconds': 3}, *S.call('m10/after', [
    ('rosa', 'Komm zur Werkstatt. Schnell. Hier stehen schwarze Wagen, und keiner davon will einen Ölwechsel.', 'Come to the garage. Fast. There are black cars outside, and none of them wants an oil change.')])])

# ---------------------------------------------------------------- act three

S.mission('m11', ('Feuer unterm Dach', 'House on Fire'),
          ('Sokolows Leute stehen vor der Werkstatt. Rosa ist noch drin.', "Sokolov's people are outside the garage. Rosa is still inside."),
          ('Die Werkstatt steht. Rosa hat drei von ihnen mit einem Drehmomentschlüssel erledigt und will nicht darüber reden.', 'The garage stands. Rosa took care of three of them with a torque wrench and does not want to talk about it.'), [
    drive(('Beeil dich zur Werkstatt', 'Hurry to the garage'), 'garage', ('Rimpleys Auto Repair', 'Rimpleys Auto Repair'), 45, log=('Rosa hat nicht aufgelegt. Man hört Glas.', 'Rosa did not hang up. You can hear glass.')),
    fight(('Verteidige die Werkstatt', 'Defend the garage'), [([2132, 69, 287], 5, 'uzi,glock_17,hk_mp5a5', 'syndicate_1,syndicate_2', 12)], ('Erste Welle', 'First wave'), call=['shout',
        ('rosa', 'Hinter der Hebebühne bin ich! Und ich hab einen Schraubenschlüssel!', 'I am behind the lift! And I have a wrench!')]),
    fight(('Halt die zweite Welle auf', 'Stop the second wave'), [([2132, 69, 300], 6, 'ak47,ump45,m870', 'syndicate_1,syndicate_2', 12)], ('Zweite Welle', 'Second wave'), enter=[give('streetlife:medkit', 2)], call=['shout',
        ('rosa', 'Da kommen noch mehr! Benny, runter!', 'There are more coming! Benny, down!')]),
    fight(('Halt die letzte Welle auf', 'Stop the last wave'), [([2132, 69, 287], 5, 'ak47,m4a1', 'syndicate_1,syndicate_2', 12), ([2140, 69, 262], 2, 'm870', 'syndicate_2', 5, 60)], ('Letzte Welle', 'Last wave')),
    talk('rosa', ('Sieh nach Rosa', 'Check on Rosa'), [
        ('rosa', 'Mir geht es gut. Der Hebebühne nicht. Frag nicht, was in dem Eimer ist.', 'I am fine. The lift is not. Do not ask what is in the bucket.'),
        ('me', 'Das war Sokolow. Und Hale hat ihnen den Weg gezeigt.', 'That was Sokolov. And Hale showed them the way.'),
        ('rosa', 'Dann hören wir auf, uns zu verstecken. Was brauchst du?', 'Then we stop hiding. What do you need?'),
        ('me', 'Dannys Wagen. Den, in dem er zuletzt saß.', "Danny's car. The one he was in last."),
        ('rosa', 'Die Polizei hat ihn verschrotten lassen. Auf dem Schrottplatz in Westwood, beim Gamma Pier. Ganz im Westen.', 'The police had it scrapped. At the scrap yard in Westwood, by Gamma Pier. All the way west.')]),
], after='m10', difficulty=4, pay=4000, retry='garage', first=[title('act3', ('Dritter Akt', 'Act Three'), ('Blut im Hafen', 'Blood in the Harbour')), doc('herald_3')])

S.mission('m12', ('Eisen und Rost', 'Iron and Rust'),
          ('Dannys letzter Wagen liegt auf dem Schrottplatz im Westen. Wenn er etwas versteckt hat, dann dort.', "Danny's last car is at the scrap yard out west. If he hid anything, he hid it there."),
          ('Unter dem Beifahrersitz: ein Foto von der Oper. Hale, Sokolows Geldkoffer und ein Mann mit sehr guten Schuhen.', "Under the passenger seat: a photo from the opera. Hale, Sokolov's money case and a man with very good shoes."), [
    drive(('Fahr zum Schrottplatz am Gamma Pier', 'Drive to the scrap yard at Gamma Pier'), 'scrap_yard', ('Schrottplatz', 'Scrap yard'), 40, call=[
        ('mack', 'Westwood ist weit. Tank voll, Magazin voll. TNT Gunshop liegt auf dem Weg.', 'Westwood is far. Full tank, full magazine. TNT Gunshop is on the way.')], log=('Einmal quer durch Greenfield.', 'Right across Greenfield.')),
    fight(('Räum den Schrottplatz', 'Clear the scrap yard'), [([-2167, 66, 1048], 5, 'ak47,m870,uzi', 'syndicate_1,syndicate_2', 10), ([-2185, 66, 1065], 3, 'scar_l,ump45', 'syndicate_1', 7)], ('Sokolows Leute', "Sokolov's people")),
    hold(('Durchsuch Dannys Wagen', "Search Danny's car"), [-2167, 66, 1048], 8, 20, 'search', ('Dannys Wagen', "Danny's car"), log=('Da steht er. Halb gepresst, halb Danny.', 'There it is. Half crushed, half Danny.')),
    fight(('Kämpf dich frei', 'Fight your way out'), [([-2167, 66, 1030], 6, 'ak47,m4a1,m870', 'syndicate_1,syndicate_2', 12)], ('Verstärkung', 'Reinforcements'), call=[
        ('viktor', 'Du suchst in meinem Müll. Das ist unhöflich. Jeder Fisch kommt an Land, weißt du.', 'You are going through my rubbish. That is impolite. Every fish comes ashore, you know.')]),
], after='m11', difficulty=4, pay=5000, retry='tnt_gunshop', extra=[S.learn('danny', 1)])

S.mission('m13', ('Großer Fang', 'The Big Catch'),
          ('Sokolow lagert sein Bargeld bei der CTN Bank in Dawson. Mack wartet seit dreißig Jahren auf einen Grund.', 'Sokolov keeps his cash at the CTN Bank in Dawson. Mack has been waiting thirty years for a reason.'),
          ('Sokolow ist pleite. Mack hat geweint und behauptet, es sei der Rauch gewesen.', 'Sokolov is broke. Mack cried and claims it was the smoke.'), [
    talk('mack', ('Plane den Coup mit Mack', 'Plan the job with Mack'), [
        ('mack', 'Dreißig Meter. Dreißig Jahre. Setz dich.', 'Thirty metres. Thirty years. Sit down.'),
        ('mack', 'Sokolow wäscht sein Geld nebenan. Nehmen wir es ihm weg, muss er selbst aus dem Loch kommen.', 'Sokolov washes his money next door. Take it from him and he has to come out of his hole himself.'),
        ('?', [('Laut: rein, bohren, raus.', 'Loud: in, drill, out.', [('mack', 'Dann nimm das. Es macht Türen auf, die keine sind.', 'Then take this. It opens doors that are not there.')], [gun('m870'), ammo('12g', 48)]),
               ('Leise: als Geldtransporter.', 'Quiet: as the cash van.', [('mack', 'Ha! Uniform liegt hinten. Riecht nach Mottenkugeln, aber sitzt. Dann steht nur die halbe Wache da.', 'Ha! The uniform is in the back. Smells of mothballs, but it fits. Then only half the guards are on.')], [{'type': 'set_quest_stage', 'quest': rid('m13'), 'stage': 's2'}])]),
        ('mack', 'Tresor aufbohren dauert eine Minute. Danach kommt jeder, der eine Marke hat. Wir treffen uns in der Werkstatt.', 'Drilling the vault takes a minute. After that comes everyone with a badge. We meet at the garage.')],
         log=('Mack hat einen Ordner. Der Ordner hat ein Register.', 'Mack has a folder. The folder has an index.')),
    then('s3', fight(('Stürm die CTN Bank', 'Storm the CTN Bank'), [([3009, 69, 331], 6, 'glock_17,deagle,hk_mp5a5', 'guard', 7)], ('CTN Bank Dawson', 'CTN Bank Dawson'))),
    fight(('Überrumple die Frühschicht der CTN Bank', 'Surprise the early shift at the CTN Bank'), [([3009, 69, 331], 2, 'glock_17,-', 'guard', 5)], ('CTN Bank Dawson', 'CTN Bank Dawson')),
    hold(('Bohr den Tresor auf', 'Drill the vault'), [3009, 69, 331], 9, 60, 'vault', ('Tresor', 'Vault'), call=[
        ('mack', 'Der Bohrer läuft! Ich hör ihn durch die Wand! Dreißig Jahre, {player}!', 'The drill is running! I can hear it through the wall! Thirty years, {player}!')],
         enter=[cmd('streetlife wanted @s atleast 2')]),
    lose_cops(4, call=[('yuki', 'Ganz Greenfield ist unterwegs zu dir. Nicht übertrieben. Ganz.', 'All of Greenfield is on its way to you. I am not exaggerating. All of it.')], enter=[give('streetlife:dollars', 1)]),
    drive(('Bring die Beute zur Werkstatt', 'Take the loot to the garage'), 'garage', ('Rimpleys Auto Repair', 'Rimpleys Auto Repair'), 20),
], after='m12', difficulty=5, pay=25000, retry='blue_dot_pawn', extra=[S.learn('mack', 1)])

S.mission('m14', ('Container 417', 'Container 417'),
          ('Laut Kassenbuch geht alles über einen Container am HOT Quay in Eastport.', 'According to the ledger everything goes through one container at HOT Quay in Eastport.'),
          ('Empfänger ist Whitlock Development. Der Mann mit den guten Schuhen heißt Preston Whitlock.', 'The consignee is Whitlock Development. The man with the good shoes is Preston Whitlock.'), [
    talk('yuki', ('Sprich mit Yuki', 'Talk to Yuki'), [
        ('yuki', 'Nummer 417. Kommt im Kassenbuch elfmal vor. Steht seit März am HOT Quay in Eastport und wird nie verladen.', 'Number 417. It is in the ledger eleven times. It has been at HOT Quay in Eastport since March and never gets loaded.'),
        ('me', 'Ein Container, der nicht reist.', 'A container that does not travel.'),
        ('yuki', 'Ein Tresor mit Kranöse. Bring einen Schneidbrenner mit. Und jemanden, der gut schießt. Also dich.', 'A safe with a lifting eye. Bring a cutting torch. And somebody who shoots well. So, you.')]),
    fight(('Räum den HOT Quay', 'Clear HOT Quay'), [([-1480, 69, 1166], 6, 'ak47,scar_l,m870', 'syndicate_1,syndicate_2', 12), ([-1450, 69, 1180], 3, 'm700,ak47', 'syndicate_1', 8)], ('HOT Quay', 'HOT Quay'),
          log=('Eastport. Hier hat Danny seine letzte Schicht gefahren.', 'Eastport. This is where Danny drove his last shift.')),
    hold(('Schneid Container 417 auf', 'Cut open container 417'), [-1480, 69, 1166], 9, 30, 'cut', ('Container 417', 'Container 417')),
    read(('Lies den Frachtbrief', 'Read the manifest'), 'manifest', enter=[doc('manifest')]),
], after='m13', difficulty=4, pay=6000, retry='eastport', extra=[S.learn('whitlock')])

S.mission('m15', ('Jeder Fisch kommt an Land', 'Every Fish Comes Ashore'),
          ('Sokolow hat kein Geld, keine Bande und keinen Container mehr. Er wartet am Epsilon Pier. Allein, sagt er.', 'Sokolov has no money, no gang and no container left. He is waiting at Epsilon Pier. Alone, he says.'),
          ('Viktor Sokolow ist tot. Er hat Danny gestoßen. Den Befehl gaben andere.', 'Viktor Sokolov is dead. He pushed Danny. Others gave the order.'), [
    drive(('Fahr zum Epsilon Pier', 'Drive to Epsilon Pier'), [-1029, 69, 1264], ('Epsilon Pier', 'Epsilon Pier'), 40, call=[
        ('viktor', 'Du hast mein Geld, meine Leute und meinen Container. Jetzt will ich dein Gesicht sehen. Epsilon Pier. Ich bin allein.', 'You have my money, my people and my container. Now I want to see your face. Epsilon Pier. I am alone.'),
        ('yuki', 'Wärmebild sagt: Er ist nicht allein.', 'Thermal says: he is not alone.')], enter=[give('streetlife:medkit', 3)]),
    fight([('Schalte Sokolows Garde aus', "Take out Sokolov's guard"), ('Töte Viktor Sokolow', 'Kill Viktor Sokolov')],
          [([-1040, 69, 1264], 5, 'ak47,scar_l,m870', 'syndicate_1,syndicate_2', 10), ([-1024, 69, 1264], 1, 'm249', 'viktor', 1, 160)], ('Viktor Sokolow', 'Viktor Sokolov'), call=['shout',
        ('viktor', 'Danny hat gebettelt, weißt du? Nicht für sich. Für die Frau in der Werkstatt.', 'Danny begged, you know? Not for himself. For the woman at the garage.'),
        ('me', 'Dann bettel du für niemanden.', 'Then you beg for nobody.')]),
], after='m14', difficulty=5, pay=10000, retry='eastport', extra=[{'type': 'wait', 'seconds': 4}, *S.call('m15/after', [
    ('rosa', 'Ist es vorbei?', 'Is it over?'),
    ('me', 'Er hat gestoßen. Bezahlt hat Whitlock. Und Hale hat weggesehen.', 'He did the pushing. Whitlock paid. And Hale looked away.'),
    ('rosa', 'Dann ist es nicht vorbei.', 'Then it is not over.')])])
S.sbt('bosses/viktor/lore', ("Viktor Sokolow, König des Hafens. Kam mit einem Fischkutter und blieb mit einer Flotte.", "Viktor Sokolov, king of the harbour. Came with a fishing boat and stayed with a fleet."))
S.sbt('bosses/viktor/tactics', ("Sein Maschinengewehr braucht lange zum Nachladen. Deckung, warten, dann schießen.", "His machine gun takes long to reload. Take cover, wait, then shoot."))
S.put('bosses', 'viktor', {'entity': {'type': 'streetlife:gangster', 'tag': 'm15_s1_b'}, 'title': S.names['viktor'], 'lore': {'unlock': {'on': ['seen', 'killed']}}, 'tactics': {'unlock': {'on': ['seen', 'killed']}}, 'participation': 0.0})

# ---------------------------------------------------------------- act four

S.mission('m16', ('Weißer Kragen', 'White Collar'),
          ('Preston Whitlock hat nie jemanden angefasst. Er unterschreibt nur. Also braucht ihr seine Unterschrift.', 'Preston Whitlock never laid a hand on anyone. He only signs. So you need his signature.'),
          ('Whitlocks Diktiergerät lag in seiner Limousine. Er diktiert alles. Wirklich alles.', "Whitlock's dictaphone was in his limousine. He dictates everything. Really everything."), [
    talk('yuki', ('Plane mit Yuki', 'Make a plan with Yuki'), [
        ('yuki', 'Whitlock. Zeitung, Türme, Spendengalas. Der Mann hat mehr Anwälte als du Patronen.', 'Whitlock. Newspaper, towers, charity balls. The man has more lawyers than you have bullets.'),
        ('yuki', 'Schritt eins: Civic Center in Ashfield, Bauamt. Ich brauche eine Minute im Netz, dann hab ich seinen Kalender.', 'Step one: Civic Center in Ashfield, planning office. I need a minute on the network, then I have his calendar.'),
        ('me', 'Und Schritt zwei?', 'And step two?'),
        ('yuki', 'Steht dann im Kalender.', 'Will be in the calendar.')], enter=[]),
    hold(('Häng dich ins Netz des Civic Center', 'Get into the Civic Center network'), 'civic_center', 14, 40, 'hack', ('Civic Center', 'Civic Center'), log=('Ashfield. Hier sind sogar die Parkbänke unbequem und teuer.', 'Ashfield. Even the benches are uncomfortable and expensive here.')),
    take(('Stiehl Whitlocks Limousine am Hilton', "Steal Whitlock's limousine at the Hilton"), 'limo', [-68, 69, -1115], 0, ('Whitlocks Limousine', "Whitlock's limousine"), goal='dunns', radius=12, call=[
        ('yuki', 'Kalender! „15 Uhr, Hilton, Massage“. Sein Wagen steht davor. Er diktiert im Auto. Alles liegt da drin.', 'Calendar! "3 pm, Hilton, massage". His car is outside. He dictates in the car. It is all in there.')]),
    lose_cops(3, t='car'),
    bring(('Bring die Limousine zu Dunns Auto Repair', 'Take the limousine to Dunns Auto Repair'), 'dunns', ('Dunns Auto Repair', 'Dunns Auto Repair'), call=[
        ('yuki', 'Dunns in Westwood nimmt sie auseinander. Rosa kennt den Chef. Sie nennt ihn „Betrüger“, aber zärtlich.', 'Dunns in Westwood will take it apart. Rosa knows the boss. She calls him a "crook", but tenderly.')]),
], after='m15', difficulty=4, pay=8000, retry='civic_center', first=[title('act4', ('Vierter Akt', 'Act Four'), ('Oben', 'The Top')), doc('herald_4')], extra=[{'type': 'wait', 'seconds': 3}, *S.call('m16/after', [
    ('whitlock', '„Notiz an mich: Hale das Mädchen aus der Bibliothek holen lassen. Und Blumen für die Oper.“', '"Note to self: have Hale pick up the girl from the library. And flowers for the opera."'),
    ('me', 'Yuki? Yuki, geh ran!', 'Yuki? Yuki, pick up!')])])

S.mission('m17', ('Hales letzter Dienst', "Hale's Last Shift"),
          ('Hale hat Yuki. Ihr Handy sendet noch: aus der Raffinerie in Westwood.', 'Hale has Yuki. Her phone is still sending: from the refinery in Westwood.'),
          ('Yuki ist frei. Hale ist aus dem Dienst ausgeschieden.', 'Yuki is free. Hale has left the force.'), [
    drive(('Fahr zur Raffinerie', 'Drive to the refinery'), 'refinery', ('Raffinerie', 'Refinery'), 45, call=[
        ('hale', 'Ihre kleine Freundin redet nicht. Sie tippt nur. Bringen Sie das Diktiergerät zur Raffinerie, dann darf sie weiter tippen.', 'Your little friend does not talk. She only types. Bring the dictaphone to the refinery and she may go on typing.')]),
    fight(('Räum die Raffinerie', 'Clear the refinery'), [([-2575, 69, 455], 5, 'm4a1,hk_mp5a5,m870', 'cop_1,cop_2', 10, None, 'cop'), ([-2560, 69, 470], 3, 'hk416d', 'swat', 6, None, 'swat')], ('Hales Leute', "Hale's people"),
          enter=[give('streetlife:medkit', 2)]),
    talk('yuki_free', ('Befrei Yuki', 'Free Yuki'), [
        ('yuki_free', 'Du hast ja ewig gebraucht. Kabelbinder. Danke.', 'You took forever. Cable ties. Thanks.'),
        ('me', 'Bist du verletzt?', 'Are you hurt?'),
        ('yuki_free', 'Nur beleidigt. Sie hat mein Passwort erraten.', 'Only insulted. She guessed my password.'),
        ('yuki_free', 'Hale ist gerade los, Streifenwagen, Richtung Westwood. Sie sammelt ihr Gold ein. Wenn sie weg ist, ist sie weg.', 'Hale just left, patrol car, towards Westwood. She is collecting her gold. Once she is gone, she is gone.')],
         enter=[appear('yuki_free', 'yuki')], actions=[cmd('kill @e[type=streetlife:npc,tag=npc_yuki_free]')]),
    chase(('Stopp Captain Hale', 'Stop Captain Hale'), 'police', 'westwood', 'm4a1', ('Captain Hale', 'Captain Hale'), call=[
        ('hale', 'Wissen Sie, was Danny gesagt hat, als er mich am Pier sah? „Gott sei Dank, Sie sind da.“', 'Do you know what Danny said when he saw me at the pier? "Thank God you are here."')]),
    lose_cops(3, call=[('yuki', 'Hale antwortet nicht mehr auf Funk. Alle anderen schon.', 'Hale no longer answers the radio. Everyone else does.')]),
], after='m16', difficulty=5, pay=9000, retry='refinery')

S.mission('m18', ('Abflug', 'Departure'),
          ('Whitlock flieht. Sein Jet steht bei Devon Westin Aviation. Danny ist tot, Sokolow ist tot, Hale ist tot. Bleibt einer.', 'Whitlock is running. His jet is at Devon Westin Aviation. Danny is dead, Sokolov is dead, Hale is dead. That leaves one.'),
          ('Preston Whitlock fliegt nirgendwohin.', 'Preston Whitlock is not flying anywhere.'), [
    drive(('Fahr zu Devon Westin Aviation am Flughafen', 'Drive to Devon Westin Aviation at the airport'), 'devon_westin', ('Devon Westin Aviation', 'Devon Westin Aviation'), 45, call=[
        ('yuki', 'Whitlock hat einen Flug angemeldet. Ziel: „weg“. Kein Witz, das steht da.', 'Whitlock has filed a flight. Destination: "away". No joke, that is what it says.'),
        ('rosa', 'Für Danny, {player}. Und dann komm nach Hause.', 'For Danny, {player}. And then come home.')], log=('Wo alles anfing: am Flughafen.', 'Where it all began: at the airport.')),
    fight(('Durchbrich Whitlocks Schutztruppe', "Break through Whitlock's guards"), [([4741, 72, -2960], 6, 'm4a1,scar_l,m870', 'guard', 12), ([4715, 72, -2945], 4, 'hk416d,p90', 'guard,pilot', 8, 30)], ('Whitlocks Schutztruppe', "Whitlock's guards"),
          enter=[give('streetlife:medkit', 3)]),
    talk('whitlock', ('Stell Preston Whitlock', 'Confront Preston Whitlock'), [
        ('whitlock', 'Ah. Die Verwandtschaft. Haben Sie eine Ahnung, was diese Schuhe kosten?', 'Ah. The next of kin. Do you have any idea what these shoes cost?'),
        ('me', 'Einen Bruder.', 'One brother.'),
        ('whitlock', 'Es war nie persönlich. Er war ein Posten. Alle sind Posten. Auch Sie. Also, reden wir über Ihre Zahl.', 'It was never personal. He was an item. Everyone is an item. You too. So let us talk about your number.'),
        ('whitlock', 'Im Koffer ist eine Viertelmillion. Sie drehen sich um, ich fliege. Oder Sie rufen die Presse, die mir nicht gehört, und bekommen: nichts. Außer recht.', 'There is a quarter of a million in the case. You turn round, I fly. Or you call the press I do not own and get: nothing. Except to be right.'),
        ('?', [('Yuki, schick alles raus. Kassetten, Kassenbuch, Diktate. An alle.', 'Yuki, send it all. Tapes, ledger, dictation. To everyone.', [
                    ('whitlock', 'Was tun Sie da? Lassen Sie das! Wissen Sie, wer ich BIN?', 'What are you doing? Stop that! Do you know who I AM?'),
                    ('me', 'In einer Stunde weiß es jeder.', 'In an hour everyone will.')], [flag('ending_money', False), flag('ending_justice')]),
               ('Gib mir den Koffer.', 'Give me the case.', [
                    ('whitlock', 'Sehen Sie. Posten geschlossen. Ihr Bruder war leider nicht so geschäftstüchtig.', 'You see. Item closed. Your brother, alas, had no head for business.'),
                    ('me', '… Der Koffer gehört mir. Vom Fliegen war keine Rede.', '... The case is mine. Nobody said anything about flying.')], [flag('ending_justice', False), flag('ending_money')])])],
         enter=[appear('whitlock', 'whitlock')], actions=[cmd('kill @e[type=streetlife:npc,tag=npc_whitlock]')]),
], after='m17', difficulty=5, pay=0, retry='airport_police')

def ending(id, flag_name, shots):
    S.put('scenes', id, {'letterbox': True, 'shots': [
        {'anchor': 'player', 'transition': 'fade', 'camera': {'from': f, 'to': t, 'duration': d, 'look': 'player', 'above_ground': 2},
         'during': [{'at': 0.8, 'line': {'text': S.tx(f'scene.{id}.{i}', text), 'duration': d - 1.4}}]} for i, (f, t, d, text) in enumerate(shots)]})
ending('ending_justice', None, [
    ([3, 3, 6], [2, 6, 12], 7, ('Am Morgen stand es überall. In jeder Zeitung, auch in seiner. Der Setzer hatte gekündigt und es trotzdem gedruckt.', 'By morning it was everywhere. In every paper, his too. The typesetter had quit and printed it anyway.')),
    ([-8, 8, 10], [-14, 16, 20], 7, ('Whitlock bekam lebenslang und eine Zelle ohne Aussicht. Die Türme wurden nie fertig. Dawson steht noch.', 'Whitlock got life and a cell without a view. The towers were never finished. Dawson still stands.')),
    ([0, 22, 26], [0, 40, 40], 8, ('Es hat Danny nicht zurückgebracht. Aber es hat seinen Namen aus dem Wasser geholt.', 'It did not bring Danny back. But it got his name out of the water.'))])
ending('ending_money', None, [
    ([3, 3, 6], [2, 6, 12], 7, ('Der Jet hob nie ab. In der Zeitung stand etwas von einem Triebwerk. Die Zeitung suchte einen neuen Eigentümer.', 'The jet never took off. The paper said something about an engine. The paper was looking for a new owner.')),
    ([-8, 8, 10], [-14, 16, 20], 7, ('Eine Viertelmillion. Danny hätte gefragt, wem sie gehört. Du hast nicht gefragt.', 'A quarter of a million. Danny would have asked whose it was. You did not ask.')),
    ([0, 22, 26], [0, 40, 40], 8, ('Die Vans fahren wieder, nachts, vom Hafen nach Ashfield. Jemand muss sie ja schicken.', 'The vans are running again, at night, from the harbour to Ashfield. Somebody has to send them.'))])

S.mission('m19', ('Für Danny', 'For Danny'),
          ('Es ist vorbei. Eine Sache fehlt noch.', 'It is over. One thing is left.'),
          ('Danny wollte, dass du nach Hause fährst. Du bist da.', 'Danny wanted you to drive home. You are here.'), [
    talk('priest', ('Besuch Danny am Rockwell-Friedhof', 'Visit Danny at Rockwell Cemetery'), [
        ('priest', 'Er hat heute Besuch gehabt. Eine Frau mit ölverschmierten Händen. Sie hat ihm Kaffee hingestellt.', 'He had a visitor today. A woman with oil on her hands. She left him a coffee.'),
        ('me', 'Der Kaffee war immer furchtbar.', 'The coffee was always terrible.'),
        ('priest', 'Das hat sie auch gesagt.', 'She said that too.'),
        ('?', [('Er hat recht bekommen, Pater.', 'He was proved right, Father.', [
                    ('priest', 'Recht ist ein kaltes Wort. Aber heute steht es ihm gut.', 'Right is a cold word. But it suits him today.')], None, has_flag('ending_justice')),
               ('Ich habe etwas für das Kirchendach.', 'I have something for the church roof.', [
                    ('priest', 'Das ist viel Geld. Ich frage nicht, woher. Dein Bruder hat immer gefragt.', 'That is a lot of money. I will not ask where from. Your brother always asked.')], None, has_flag('ending_money')),
               ('Lass uns einen Moment allein.', 'Give us a moment.', [('priest', 'Natürlich.', 'Of course.')])])],
         log=('Rosa hat gesagt: „Und dann komm nach Hause.“', 'Rosa said: "And then come home."')),
], after='m18', difficulty=1, pay=1000, checkpoint=0, retry='cemetery', passed=False, extra=[
    {'type': 'fade', 'in': 1, 'stay': 2, 'out': 1}, {'type': 'wait', 'seconds': 1.5},
    title('end', ('BLUTGELD', 'BLOOD MONEY'), ('Ende', 'The End'), 120), {'type': 'wait', 'seconds': 8},
    title('end2', ('Die Stadt gehört dir', 'The city is yours'), ('Rennen, Aufträge und Kassetten warten noch', 'Races, jobs and tapes are still waiting'), 100),
    tip('map', ('Diese Stadt wurde über mehr als zehn Jahre vom Greenfield-Team gebaut: www.greenfieldmc.net', 'This city was built over more than ten years by the Greenfield team: www.greenfieldmc.net'))])

for name, reward in (('ending_justice', [pay(15000), own('sports')]), ('ending_money', [pay(250000), own('limo')])):
    S.put('events', name, {'trigger': {'type': 'quest_state_changed', 'quest': rid('m18'), 'state': 'completed'}, 'conditions': has_flag(name), 'once': 'party',
                           'actions': [{'type': 'wait', 'seconds': 5}, {'type': 'play_scene', 'scene': rid(name)}, *reward]})

# ---------------------------------------------------------------- side jobs

def side(id, *a, **k):
    return S.mission(id, *a, checkpoint=0, chapter='side', **{'category': 'side', **k})

# Rosa: parcels against the clock.
PARCELS = [
    ('palma', 'burgershot_palma', ('BurgerShot Palma', 'BurgerShot Palma'), 330, 700, ('Ersatzteile für die Fritteuse', 'Spare parts for the fryer')),
    ('library', 'geu_library', ('GEU-Bibliothek', 'GEU library'), 150, 350, ('Überfällige Bücher. Danny lieh sich alles', 'Overdue books. Danny borrowed everything')),
    ('airport', 'start', ('Greenfield International', 'Greenfield International'), 300, 800, ('Ein Koffer, der ohne Besitzer gelandet ist', 'A suitcase that landed without its owner')),
]
for id, place, name, seconds, money, what in PARCELS:
    q = f'side/parcel_{id}'
    side(q, (f'Eilpaket: {name[0]}', f'Express parcel: {name[1]}'), (f'{what[0]}. Rosa hat es versprochen, du fährst es.', f'{what[1]}. Rosa promised, you drive.'), ('Pünktlich. Fast unheimlich.', 'On time. Almost creepy.'), [
        stage((f'Bring das Paket nach: {name[0]}', f'Take the parcel to: {name[1]}'), None, [cmd(f'streetlife order {tag(q, "clock")} timer {seconds} streetlife.timer'), give('streetlife:package')], [(name, place)],
              [{'type': 'area_entered', 'area': {'center': pos(place), 'radius': 16}}], [f'/tp @s {xyz(place)}'], [f'timeout/{tag(q, "clock")}'])],
         pay=money, repeatable=True, difficulty=1, extra=[cmd('clear @s streetlife:package 1')], on_failed=[cmd('clear @s streetlife:package 1')])

# Chispa: races and a shopping list.
def loop(route, laps=1):
    r = ROUTES[route]
    pts = [[x, r['y'], z] for x, z in r['points']]
    return pts[1:] + pts[:1] if laps == 1 else (pts[1:] + pts[:1]) * laps
RACES = [('palma', ('Palma-Runde', 'Palma lap'), 105, 1500, 2), ('westwood', ('Westwood-Ring', 'Westwood ring'), 125, 2000, 3), ('ashfield', ('Ashfield bei Nacht', 'Ashfield by night'), 70, 2500, 4)]
for route, name, seconds, money, level in RACES:
    q = f'side/race_{route}'
    r = ROUTES[route]
    first = [r['points'][0][0], r['y'], r['points'][0][1]]
    side(q, (f'Straßenrennen: {name[0]}', f'Street race: {name[1]}'), ('Vier Ecken, eine Uhr, keine Regeln.', 'Four corners, one clock, no rules.'), ('Erste Reihe. Erste Runde. Erster.', 'First row. First lap. First.'), [
        drive(('Fahr mit deinem Wagen zum Start', 'Drive your car to the start'), first, ('Start', 'Start'), 14),
        *race(('Kontrollpunkt', 'Checkpoint'), loop(route), seconds, ('Kontrollpunkt', 'Checkpoint'))], pay=money, repeatable=True, difficulty=level)

CARS = [('suv', [3428.5, 77, -1656.5], 270, ('einen Ridgeback am Flughafen', 'a Ridgeback at the airport'), 2500), ('van', [-2108.5, 69, 228], 180, ('einen Hauler beim TNT Gunshop', 'a Hauler at the TNT Gunshop'), 3500),
        ('pickup', [4822.5, 70, -25.5], 90, ('einen Longhorn am Golfclub', 'a Longhorn at the golf club'), 2500), ('sports', [4861.5, 71, 742.5], 180, ('einen Serpente GT in Palma', 'a Serpente GT in Palma'), 6000)]
steps = []
for i, (car, where, yaw, what, money) in enumerate(CARS):
    steps += [take((f'Stiehl {what[0]}', f'Steal {what[1]}'), car, where, yaw, (f'Wagen {i + 1}', f'Car {i + 1}'), goal=[4396, 67, 482], radius=10, t=f'car{i}', enter=[pay(CARS[i - 1][4])] if i else []),
              bring((f'Bring ihn zu Chispa ({i + 1}/4)', f'Take it to Chispa ({i + 1}/4)'), [4396, 67, 482], ('Los Llanos Customs', 'Los Llanos Customs'), t=f'car{i}', enter=[cmd('streetlife wanted @s atleast 1')])]
side('side/list', ('Chispas Einkaufsliste', "Chispa's shopping list"), ('Vier Kunden, vier Autos, vier Leute, die bald zu Fuß gehen.', 'Four customers, four cars, four people who will soon be walking.'),
     ('Die Liste ist leer. Chispa schreibt schon an der nächsten.', 'The list is done. Chispa is already writing the next one.'), steps, pay=CARS[-1][4] + 5000, difficulty=3)

# Mack: contracts.
HIDEOUTS = [
    ('motel', ('Zimmer 12', 'Room 12'), [4545, 76, 1102], ('Sundrop Motel', 'Sundrop Motel'), 5, 'glock_17,uzi', 'gang_1,gang_2', 1200, ('Cuervos im Sundrop Motel. Sie zahlen nicht mal das Zimmer.', 'Cuervos at the Sundrop Motel. They do not even pay for the room.')),
    ('hardcore', ('Die Konkurrenz', 'The Competition'), [-2012, 69, -1001], ('Hardcore Pawn', 'Hardcore Pawn'), 6, 'uzi,m870', 'pier_1,pier_2', 1800, ('Hardcore Pawn in Northpark verkauft meine eigene Uhr. An mich.', 'Hardcore Pawn in Northpark is selling my own watch. To me.')),
    ('springfield', ('Endstation', 'End of the Line'), [-2186, 69, -1375], ('Rangierbahnhof Springfield', 'Springfield rail yard'), 7, 'ak47,ump45,uzi', 'syndicate_1,syndicate_2', 2600, ('Sokolows Reste laden am Rangierbahnhof Springfield um.', "What is left of Sokolov's lot is shifting goods at the Springfield rail yard.")),
    ('gamma', ('Letzte Schicht', 'Last Shift'), [-1029, 69, 1264], ('Epsilon Pier', 'Epsilon Pier'), 9, 'ak47,m4a1,m870', 'syndicate_1,syndicate_2', 4000, ('Am Epsilon Pier will jemand den Thron. Der Thron ist ein Klappstuhl, aber trotzdem.', 'Somebody at Epsilon Pier wants the throne. The throne is a folding chair, but still.')),
]
for i, (id, name, where, place, n, guns, skins, money, why) in enumerate(HIDEOUTS):
    side(f'side/hit_{id}', (f'Macks Liste: {name[0]}', f"Mack's list: {name[1]}"), why, ('Von der Liste gestrichen.', 'Crossed off the list.'), [
        fight((f'Räum auf: {place[0]}', f'Clear out: {place[1]}'), [(where, n, guns, skins, 10)], place)], pay=money, repeatable=True, category='contract', difficulty=2 + min(3, i))

# Yuki: four antennas.
MASTS = [([4682, 76, -1396], ('CTN Centre', 'CTN Centre')), ([-2677, 69, -1854], ('Greenfield Tech Center', 'Greenfield Tech Center')), ([1868, 84, -562], ('Wasserman Arena', 'Wasserman Arena')), ([-355, 70, -1073], ('Museum für moderne Kunst', 'Museum of Contemporary Art'))]
side('side/masts', ('Freies Netz', 'Free Network'), ('Yuki will vier Antennen übernehmen. Für die Wissenschaft. Und für Pizza-Rabatte.', 'Yuki wants to take over four antennas. For science. And pizza discounts.'),
     ('Yuki hört jetzt alles. Sie sagt, es sei meistens langweilig.', 'Yuki now hears everything. She says it is mostly boring.'),
     [hold((f'Verbinde den Sender: {name[0]} ({i + 1}/4)', f'Connect the transmitter: {name[1]} ({i + 1}/4)'), where, 16, 20, 'upload', name) for i, (where, name) in enumerate(MASTS)], pay=8000, difficulty=2)

# Danny's tapes: all at once, in any order.
def tapes(s, q, id):
    key = f'quest.{q}'
    node = {'id': id, 'log': s.tx(key + '.log', ('Acht Kassetten an acht Orten. Danny hat sie dort gelassen, wo er gern war.', 'Eight tapes in eight places. Danny left them where he liked to be.')), 'objectives': [], 'waypoints': [], 'solve': []}
    for i, (tid, where, name, _, _) in enumerate(TAPES, 1):
        area = {'type': 'area_entered', 'area': {'center': where, 'radius': 11}}
        node['objectives'].append({'id': f't{i}', 'trigger': area, 'text': s.tx(f'{key}.t{i}', (f'Kassette {i}: {name[0]}', f'Tape {i}: {name[1]}'))})
        w = s.way(q, id, s.tx(f'{key}.w{i}', name), where, 0, '#C79A2B', 'question', n=f't{i}')
        s.files[f'waypoints/{NS}/{q}/{id}t{i}.json']['conditions'] = no(has_flag(f'tape_{i}'))
        node['waypoints'].append(w)
        s.put('events', f'tape_{i}', {'trigger': area, 'conditions': [quest(q, stage=id), no(has_flag(f'tape_{i}'))], 'actions': [flag(f'tape_{i}'), doc(f'tape_{i}'), sound('star')]})
        node['solve'] += [f'/tp @s {xyz(where)}', 'wait 30']
    return node
side('side/tapes', ('Dannys Kassetten', "Danny's Tapes"), ('Danny hat acht Kassetten in der Stadt versteckt. Ein Kassettendeck kann niemand hacken. Hefte den Auftrag im Story-Menü an, dann zeigt die Karte die Orte.', 'Danny hid eight tapes around the city. Nobody can hack a tape deck. Pin the job in the story menu to see the places.'),
     ('Alle acht. Rosa hat die siebte dreimal gehört.', 'All eight. Rosa listened to the seventh three times.'), [tapes], pay=8000, difficulty=1,
     start={'type': 'quest_state_changed', 'quest': rid('m02'), 'state': 'completed'}, extra=[own('suv')])
# Eight goals and markers at once would bury the mission: the tracker goes back to that one.
S.files[f'quests/{NS}/side/tapes.json']['on_start'] = [{'type': 'wait', 'seconds': 1}, cmd('storybound quest track @s'), cmd('storybound quest track @s ' + rid('m03'))]
# Dying does not lose the tapes.
del S.files[f'quests/{NS}/side/tapes.json']['fail_when']

# ---------------------------------------------------------------- what people say otherwise

begin = lambda q: [set_quest(q, 'unknown'), set_quest(q, 'active')]
free = lambda q: no(quest(q, 'active'))
def offers(rows):
    return [(de, en, sub, begin(q), [*c, free(q)]) for de, en, sub, q, *c in rows]

S.says('rosa', S.dialogue('rosa', [
    ('rosa', 'Was brauchst du?', 'What do you need?'),
    ('?', [*offers([(f'Eilpaket: {n[0]} ({m} $)', f'Express parcel: {n[1]} (${m})', [('rosa', 'Die Uhr läuft. Das Paket auch, wenn du bremst.', 'The clock is running. So is the parcel, if you brake.')], f'side/parcel_{i}', quest('m02', 'completed')) for i, _, n, _, m, _ in PARCELS]),
           ('Wie geht es dir?', 'How are you?', [('rosa', 'Frag mich, wenn der Auspuff dran ist. Also nie.', 'Ask me when the exhaust is on. So never.')]),
           ('Erzähl mir von Danny.', 'Tell me about Danny.', [('rosa', 'Er hat jedem Wagen einen Namen gegeben. Der Nimble heißt „Morgen“. Weil er morgen fertig wird.', 'He gave every car a name. The Nimble is called "Tomorrow". Because it will be done tomorrow.')]),
           ('Nichts. Bis dann.', 'Nothing. See you.')])], npc='rosa'))
S.says('mack', S.dialogue('mack', [
    ('mack', 'Kaufst du was, oder atmest du nur?', 'Are you buying, or just breathing?'),
    ('?', [*offers([(f'Auftrag: {n[0]} ({m} $)', f'Contract: {n[1]} (${m})', [('mack', *why)], f'side/hit_{i}', quest(after, 'completed')) for (i, n, _, _, _, _, _, m, why), after in zip(HIDEOUTS, ('m03', 'm06', 'm15', 'm15'))]),
           ('Warum „Onkel“?', 'Why "uncle"?', [('mack', 'Weil „Hehler“ schlecht auf Visitenkarten aussieht.', 'Because "fence" looks bad on a business card.')]),
           ('Ich atme nur.', 'Just breathing.')])], npc='mack'))
S.says('chispa', S.dialogue('chispa', [
    ('chispa', 'Sag mir, dass du was Schnelles vorhast.', 'Tell me you are planning something fast.'),
    ('?', [*offers([(f'Rennen: {n[0]} ({m} $)', f'Race: {n[1]} (${m})', [('chispa', f'{s} Sekunden, vier Ecken. Nimm dein bestes Auto. Oder irgendeins, das gerade herumsteht.', f'{s} seconds, four corners. Take your best car. Or any that happens to be around.')], f'side/race_{r}', quest('m05', 'completed')) for r, n, s, m, _ in RACES]),
           *offers([('Was steht auf deiner Liste?', 'What is on your list?', [('chispa', 'Vier Autos. Alle verkauft. Keins davon gehört mir. Noch.', 'Four cars. All sold. None of them mine. Yet.')], 'side/list', quest('m05', 'completed'), no(quest('side/list', 'completed')))]),
           ('Nur gucken.', 'Just looking.')])], npc='chispa'))
S.says('yuki', S.dialogue('yuki', [
    ('yuki', 'Leise. Ich höre drei Funkkanäle und einen Podcast.', 'Quiet. I am listening to three radio channels and a podcast.'),
    ('?', [*offers([('Brauchst du Hilfe?', 'Do you need help?', [('yuki', 'Vier Antennen. Danach gehört das Netz uns. Also mir. Du darfst mitlesen.', 'Four antennas. After that the network is ours. Well, mine. You may read along.')], 'side/masts', quest('m08', 'completed'), no(quest('side/masts', 'completed')))]),
           ('Wie lange studierst du schon?', 'How long have you been studying?', [('yuki', 'Ja.', 'Yes.')]),
           ('Schon weg.', 'Already gone.')])], npc='yuki'), conditions=any_of(quest('m07', 'active'), quest('m07', 'completed')))
S.says('yuki', S.dialogue('yuki_before', [('yuki', 'Kennen wir uns? Nein? Dann psst.', 'Do we know each other? No? Then shh.')], npc='yuki'), -10)
S.says('hale', S.dialogue('hale', [('hale', 'Wenn Sie ein Verbrechen melden wollen, ziehen Sie eine Nummer. Wenn Sie eins begangen haben, auch.', 'If you want to report a crime, take a number. If you have committed one, the same.')], npc='hale'), conditions=no(quest('m10', 'completed')))
S.says('hale', S.dialogue('hale_after', [('hale', 'Kein Wort hier drin. Zu viele Kameras. Draußen gehören Sie mir.', 'Not a word in here. Too many cameras. Outside, you are mine.')], npc='hale'), -5)
S.says('priest', S.dialogue('priest', [
    ('priest', 'Setz dich ruhig. Hier hat es niemand eilig.', 'Do sit down. Nobody here is in a hurry.'),
    ('?', [('Beten Sie für mich?', 'Will you pray for me?', [('priest', 'Täglich. Du machst es mir nicht leicht.', 'Daily. You do not make it easy.')]), ('Auf Wiedersehen, Pater.', 'Goodbye, Father.')])], npc='priest'))

# The jobs app: start a failed or stuck mission again, call off a side job.
app = []
for j in S.jobs:
    q = j['id']
    if j['main']:
        again = [cmd(f'streetlife cancel {re.sub(chr(92) + "W", "_", q)}_'), set_quest(q, 'unknown'), set_quest(q, 'active')]
        if j['checkpoint']:
            again.append({'type': 'set_quest_stage', 'quest': rid(q), 'stage': j['checkpoint']})
        again += [cmd(f'streetlife tp @s {j["retry"]}'), give('streetlife:medkit')]
        stuck = any_of(quest(q, 'failed'), {'type': 'all', 'conditions': [quest(q, 'active')] + ([no(quest(q, stage='s0'))] if j['checkpoint'] else [])})
        app.append((f'Neu versuchen: {j["title"][0]}', f'Try again: {j["title"][1]}', None, again, stuck))
    elif q != 'side/tapes':
        app.append((f'Absagen: {j["title"][0]}', f'Call off: {j["title"][1]}', None, [set_quest(q, 'failed')], quest(q, 'active')))
S.dialogue('phone/job', [('phone', 'Offene Aufträge', 'Open jobs'), ('?', [*app, ('Zurück', 'Back')])])
S.put('events', 'phone_job', {'trigger': custom('phone_job'), 'actions': {'type': 'start_dialogue', 'dialogue': rid('phone/job')}})

# ---------------------------------------------------------------- chapters, project

def chapter(id, order, icon, name, quests, columns=3):
    S.put('chapters', id, {'title': S.tx('chapter.' + id, name), 'order': order, 'icon': icon,
                           'nodes': [{'type': 'quest', 'id': rid(q), 'x': 40 + i % columns * 200, 'y': 40 + i // columns * 90} for i, q in enumerate(quests)]})
chapter('act1', 1, 'streetlife:car_key', ('Akt 1: Heimkehr', 'Act 1: Homecoming'), [f'm0{i}' for i in range(1, 6)])
chapter('act2', 2, 'streetlife:usb_stick', ('Akt 2: Schmutziges Wasser', 'Act 2: Dirty Water'), ['m06', 'm07', 'm08', 'm09', 'm10'])
chapter('act3', 3, 'streetlife:ledger', ('Akt 3: Blut im Hafen', 'Act 3: Blood in the Harbour'), ['m11', 'm12', 'm13', 'm14', 'm15'])
chapter('act4', 4, 'streetlife:dollars', ('Akt 4: Oben', 'Act 4: The Top'), ['m16', 'm17', 'm18', 'm19'])
chapter('side', 5, 'streetlife:phone', ('Nebenjobs', 'Side jobs'), [j['id'] for j in S.jobs if not j['main']])
S.files['project.json'] = {'title': 'Greenfield Stories: Blutgeld', 'enabled': True, 'source_language': 'de_de', 'languages': ['de_de', 'en_us'], 'namespace': NS, 'track_given_quests': True, 'difficulty': {'style': 'stars'}}

def declare(name, about, ns=NS, scope='party'):
    S.files[f'flags/{ns}/{name}.json'] = {'type': 'bool', 'scope': scope, 'description': about}
declare('failed', 'Set by Streetlife for a moment after the player was wasted or busted.', 'streetlife', 'player')
declare('ending_justice', 'Whitlock was handed to the press.')
declare('ending_money', "The player took Whitlock's money.")
for i in range(1, 9):
    declare(f'tape_{i}', f"Danny's tape {i} was found.")

if __name__ == '__main__':
    S.write()
    test = ROOT / 'story/build/solution'
    test.mkdir(parents=True, exist_ok=True)
    for id, lines in S.solution:
        (test / (id.replace('/', '_') + '.txt')).write_text('\n'.join(lines) + '\n')
    words = [sum(len(t.split()) for t in S.lang[l].values()) + sum(len(t.split()) for f, t in S.texts.items() if l in f) for l in ('de_de', 'en_us')]
    print(f'{len(S.jobs)} quests, {len(S.files)} files, {words[0]} German and {words[1]} English words')
