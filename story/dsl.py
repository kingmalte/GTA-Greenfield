"""A small language for GTA-like missions. It writes a Storybound story: quests, dialogues, waypoints, events, texts.

Every text is a pair (German, English). Coordinates belong to the Greenfield map, version 0.5.4.
"""
import json
import re
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / 'mod/src/main/resources/data/streetlife/streetlife'
NS = 'greenfield'
PLACES = json.load(open(DATA / 'places/places.json'))
PEOPLE = json.load(open(DATA / 'people/people.json'))
ROUTES = json.load(open(DATA / 'routes/traffic.json'))
ORDER = '/streetlife order '


def rid(path):
    return f'{NS}:{path}'


def pos(p):
    """A place id or a position."""
    return list(PLACES[p]['pos']) if isinstance(p, str) else list(p)


def xyz(p):
    return ' '.join(str(v) for v in pos(p))


def cmd(command):
    return {'type': 'run_command', 'command': command.removeprefix('/')}


def give(item, count=1):
    return {'type': 'give_item', 'item': item, 'count': count}


def flag(key, value=True):
    return {'type': 'set_flag', 'key': rid(key), 'scope': 'party', 'value': value}


def has_flag(key, value=True):
    return {'type': 'flag', 'key': rid(key), 'scope': 'party', 'value': value}


def quest(q, state=None, stage=None):
    return {'type': 'quest', 'quest': rid(q), **({'state': state} if state else {}), **({'stage': stage} if stage else {})}


def set_quest(q, state):
    return {'type': 'set_quest_state', 'quest': rid(q), 'state': state}


def custom(name):
    return {'type': 'custom', 'id': 'streetlife:' + name}


def no(condition):
    return {'type': 'not', 'condition': condition}


def any_of(*c):
    return {'type': 'any', 'conditions': list(c)}


def sound(name, pitch=1.0):
    return {'type': 'play_sound', 'sound': 'streetlife:' + name, 'pitch': pitch}


class Story:
    def __init__(self, folder):
        self.folder = folder
        self.files = {}
        self.lang = {'de_de': {}, 'en_us': {}}
        self.texts = {}
        self.names = {}
        self.bindings = {}
        self.jobs = []
        self.solution = []
        self.contacts = {}

    # --- texts ---

    def tx(self, key, text):
        """Stores a text and returns how a node refers to it."""
        key = f'{NS}.{key}'
        for lang, s in zip(('de_de', 'en_us'), text):
            assert s and '%' not in s, (key, s)
            old = self.lang[lang].setdefault(key, s.replace('{player}', '%s'))
            assert old == s.replace('{player}', '%s'), f'{key} is used twice'
        assert ('{player}' in text[0]) == ('{player}' in text[1]), key
        assert text[0].count('{player}') < 2 and text[1].count('{player}') < 2, key
        return {'key': key, 'args': ['{player}']} if '{player}' in text[0] else key

    def put(self, kind, name, node):
        f = f'{kind}/{NS}/{name}.json'
        assert f not in self.files, f
        self.files[f] = node
        return rid(name)

    def sbt(self, name, text):
        for lang, s in zip(('de_de', 'en_us'), text):
            self.texts[f'texts/{lang}/{NS}/{name}.sbt'] = s.strip() + '\n'

    # --- people and dialogues ---

    def person(self, id, name, at=None, tag=None, chatter=None):
        self.names[id] = self.tx(f'npc.{id}', name)
        if at is not None:
            self.contacts[id] = list(at)
            self.bindings[id] = {'tag': tag or 'npc_' + id, 'dialogues': [], 'chatter': chatter}

    def dialogue(self, id, lines, npc=None, hud=False, actions=None):
        """Lines are (speaker, de, en); a choice is ('?', [(de, en, lines, actions, conditions), ...])."""
        nodes, speakers = {}, set()
        base = 'dialogue.' + id.replace('/', '.')

        def build(block, prefix, after):
            """Writes the lines and returns the first node's id."""
            ids = [f'{prefix}{i}' for i in range(len(block))]
            for i, line in enumerate(block):
                nxt = ids[i + 1] if i + 1 < len(block) else after
                me = ids[i]
                if line[0] == '?':
                    options = []
                    for n, o in enumerate(line[1]):
                        de, en, sub, act, cond = (*o, *[None] * (5 - len(o)))
                        opt = {'id': f'o{n}', 'text': self.tx(f'{base}.{me}.o{n}', (de, en))}
                        if cond:
                            opt['conditions'] = cond
                        if act:
                            opt['actions'] = act
                        opt['next'] = build(sub, f'{me}_{n}_', nxt) if sub else nxt
                        options.append(opt)
                    nodes[me] = {'type': 'choice', 'options': options}
                elif line[0] == '!':
                    nodes[me] = {'type': 'action', 'actions': line[1], 'next': nxt}
                elif line[0] == '@':
                    nodes[me] = {'type': 'jump', 'dialogue': rid(line[1])}
                else:
                    who = line[0]
                    if who != 'me':
                        speakers.add(who)
                    nodes[me] = {'type': 'line', 'speaker': 'player' if who == 'me' else who, 'text': self.tx(f'{base}.{me}', line[1:3]), 'next': nxt}
            return ids[0]

        end = '@end'
        if actions:
            nodes['done'] = {'type': 'end', 'actions': actions}
            end = 'done'
        start = build(lines, 'n', end)
        parts = {}
        for s in sorted(speakers | ({npc} if npc else set())):
            if s == npc:
                parts[s] = {'type': 'bound', 'name': self.names[s]}
            else:
                parts[s] = {'type': 'virtual', 'name': self.names[s]}
                if (ROOT / f'mod/src/main/resources/assets/streetlife/textures/portrait/{s}.png').exists():
                    parts[s]['portrait'] = f'streetlife:textures/portrait/{s}.png'
        node = {'participants': parts, 'start': start, 'nodes': nodes}
        if hud:
            node.update(presentation='hud', broadcast=False)
        elif not npc:
            node.update(broadcast=False, camera='off')
        return self.put('dialogues', id, node)

    def says(self, npc, dialogue, priority=0, conditions=None):
        e = {'dialogue': dialogue}
        if priority:
            e['priority'] = priority
        if conditions:
            e['conditions'] = conditions
        self.bindings[npc]['dialogues'].append(e)

    def call(self, id, lines):
        """A phone call: the phone rings, then the lines run as subtitles. A list that begins with 'shout' is said on the spot."""
        if lines[0] == 'shout':
            return [{'type': 'start_dialogue', 'dialogue': self.dialogue('call/' + id, lines[1:], hud=True)}]
        d = self.dialogue('call/' + id, lines, hud=True)
        return [sound('phone'), {'type': 'wait', 'seconds': 1.6}, {'type': 'start_dialogue', 'dialogue': d}]

    # --- documents, codex ---

    def document(self, id, kind, title, text, category=None):
        self.sbt(id, text)
        return self.put('documents', id, {'kind': kind, 'title': self.tx('document.' + id.replace('/', '.'), title),
                                          'journal': {'add_on_read': True, **({'category': category} if category else {})}})

    def codex(self, id, category, title, *sections):
        out = []
        for i, (head, text) in enumerate(sections):
            s = {'id': f's{i}', 'unlock': {'on': ['manual']}}
            if head:
                s['title'] = self.tx(f'codex.{id}.s{i}', head)
            self.sbt(f'codex/{id}/s{i}', text)
            out.append(s)
        self.put('codex', id, {'category': category, 'title': self.tx('codex.' + id, title), 'sections': out, 'show_kills': False})

    @staticmethod
    def learn(entry, section=0):
        return {'type': 'unlock_codex', 'entry': rid(entry), 'section': f's{section}', 'target': 'party'}

    # --- missions ---

    def mission(self, id, title, text, done, stages, after=None, start=None, conditions=None, category='main', difficulty=2, pay=0, extra=(), first=(),
                retry=None, checkpoint=1, repeatable=False, chapter=None, scope='party', on_failed=(), time_limit=None, passed=True):
        """One quest. ``after`` names the mission it follows; ``checkpoint`` is the stage a new attempt starts at."""
        key = 'quest.' + id
        out, sol, skip = [], [], None
        for i, s in enumerate(stages):
            st = s(self, id, f's{i}')
            solve = st.pop('solve', [])
            if skip in (None, f's{i}'):  # a stage only the other branch reaches is left out
                sol += [f'# {id} s{i}', f'expect {rid(id)} s{i}', *solve]
                skip = st.get('next')
            out.append(st)
        sol.append(f'expect {rid(id)} completed')
        q = {
            'category': category, 'scope': scope, 'difficulty': difficulty, 'title': self.tx(key + '.title', title),
            'text': {'active': self.tx(key + '.active', text), 'completed': self.tx(key + '.completed', done), 'failed': self.tx(key + '.failed', (
                'Das ging schief. Über die Auftrags-App auf deinem Handy kannst du es noch einmal versuchen.',
                'That went wrong. The jobs app on your phone lets you try again.') if category == 'main' else (
                'Das ging schief. Wer dir den Job gab, gibt ihn dir wieder.', 'That went wrong. Whoever gave you this job will give it to you again.'))},
            'stages': out,
        }
        if after:
            q['start'] = {'trigger': {'type': 'quest_state_changed', 'quest': rid(after), 'state': 'completed'}}
        elif start:
            q['start'] = {'trigger': start}
        if conditions:
            q['start']['conditions'] = conditions
        failed = {'type': 'flag', 'key': 'streetlife:failed', 'scope': 'player'}
        calm = [f's{i}' for i in range(checkpoint)] if category == 'main' else []
        q['fail_when'] = [failed] + [no(quest(id, stage=s)) for s in calm]
        if first:
            q['on_start'] = list(first)
        tag = re.sub(r'\W', '_', id)
        q['on_failed'] = [cmd(f'streetlife cancel {tag}_'), *on_failed]
        if category == 'main':
            q['on_failed'] += [{'type': 'wait', 'seconds': 8}, {'type': 'start_dialogue', 'dialogue': rid('phone/job')}]
        q['on_complete'] = [cmd(f'streetlife cancel {tag}_'), *([sound('passed')] if passed else []), *extra]
        if pay:
            q['rewards'] = {'actions': [cmd(f'streetlife money @s add {pay}')], 'claim': False}
        if passed:
            money = f'{pay:,}'
            q['screen_text'] = {'completed': self.tx(key + '.passed', (f'Auftrag erledigt! + {money.replace(",", ".")} $', f'Mission passed! + ${money}') if pay else ('Auftrag erledigt!', 'Mission passed!')),
                                'failed': self.tx(key + '.lost', ('Auftrag gescheitert', 'Mission failed'))}
        if repeatable:
            q['repeatable'] = True
        if time_limit:
            q['time_limit'] = time_limit
        self.put('quests', id, q)
        # What must not get lost: a mission car, the timer.
        for i, s in enumerate(out):
            for trigger in s.pop('fails', []):
                self.put('events', f'{id}/fail_{i}_{trigger.split("/")[0]}_{trigger.split("_")[-1]}', {'trigger': custom(trigger), 'conditions': quest(id, stage=s['id']), 'actions': set_quest(id, 'failed')})
        self.jobs.append(dict(id=id, title=title, main=category == 'main', retry=retry, checkpoint=f's{checkpoint}' if checkpoint else None))
        if category == 'main' or chapter:
            self.solution.append((id, sol))
        return id

    def way(self, quest_id, stage, name, target, radius=0, color=None, marker=None, n=''):
        w = {'name': name, 'target': target if isinstance(target, dict) else {'pos': pos(target)}, 'quest': rid(quest_id), 'stage': stage}
        if radius:
            w['radius'] = radius
        if color:
            w['color'] = color
        if marker:
            w['marker'] = marker
        return self.put('waypoints', f'{quest_id}/{stage}{n}', w)

    # --- files ---

    def write(self):
        for id, b in self.bindings.items():
            node = {'entity': {'type': 'streetlife:npc', 'tag': b['tag']}, 'display_name': self.names[id], 'dialogues': b['dialogues'], 'invulnerable': True,
                    'movement': 'stay', 'override_interact': True}
            if b['chatter']:
                self.put('phrases', id, {'lines': [self.tx(f'phrase.{id}.{i}', p) for i, p in enumerate(b['chatter'])]})
                node['chatter'] = {'phrases': rid(id), 'radius': 7, 'min_interval': 18, 'max_interval': 45}
            self.put('npc_bindings', id, node)
        shutil.rmtree(self.folder, ignore_errors=True)
        for name, node in {**self.files, 'lang/de_de.json': self.lang['de_de'], 'lang/en_us.json': self.lang['en_us']}.items():
            f = self.folder / name
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text(json.dumps(node, ensure_ascii=False, indent=2) + '\n')
        for name, text in self.texts.items():
            f = self.folder / name
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text(text)


# --- stages: each returns a function that writes itself for its mission ---

def stage(objective, log=None, enter=(), way=None, triggers=(), solve=(), fails=(), hints=(), optional=()):
    """``triggers``: one trigger, or several that all have to happen; ``way``: a list of waypoint arguments."""
    def make(s, q, id):
        key = f'quest.{q}.{id}'
        node = {'id': id}
        if log:
            node['log'] = s.tx(key + '.log', log)
        obj = []
        for i, t in enumerate(triggers):
            text = objective[i] if isinstance(objective, list) else objective
            o = {'id': f'o{i}', 'trigger': t, 'text': s.tx(f'{key}.o{i}', text)}
            if hints and i == 0:
                o['hints'] = [{'text': s.tx(f'{key}.h{n}', h), 'after': 45 * (n + 1)} for n, h in enumerate(hints)]
            obj.append(o)
        node['objectives'] = obj
        e = enter(s, q, id) if callable(enter) else list(enter)
        if e:
            node['on_enter'] = e
        ways = []
        for i, w in enumerate(way or ()):
            name, target, *rest = w
            ways.append(s.way(q, id, s.tx(f'{key}.w{i}', name), target, *rest, n='abcdefgh'[i]))
        if ways:
            node['waypoints'] = ways
        node['solve'] = [x for x in solve]
        node['fails'] = [x for x in fails]
        return node
    return make


def tag(q, name):
    return re.sub(r'\W', '_', q) + '_' + name


def talk(npc, objective, lines, actions=None, log=None, enter=(), extra=()):
    """Go to somebody and talk."""
    def make(s, q, id):
        d = s.dialogue(f'{q}/{id}', lines, npc=npc, actions=actions)
        s.says(npc, d, 50, quest(q, stage=id))
        key = f'quest.{q}.{id}'
        at = s.contacts[npc]
        node = {'id': id, 'objectives': [{'id': 'talk', 'trigger': {'type': 'dialogue_ended', 'dialogue': d}, 'text': s.tx(key + '.o0', objective)}],
                'waypoints': [s.way(q, id, s.names[npc], at)],
                'solve': [f'/tp @s {at[0]} {at[1]} {at[2] + 2.2}', 'wait 60', f'/execute as @s at @s anchored eyes facing entity @e[tag={s.bindings[npc]["tag"]},limit=1,sort=nearest] eyes run tp @s ~ ~ ~ ~ ~', 'wait 30', 'key key.storybound.talk press', 'dialogue']}
        if log:
            node['log'] = s.tx(key + '.log', log)
        e = enter(s, q, id) if callable(enter) else list(enter)
        if e:
            node['on_enter'] = e
        return node
    return make


def go(objective, place, name, radius=10, enter=(), log=None, hints=()):
    at = pos(place)
    return stage(objective, log, enter, [(name, at)], [{'type': 'area_entered', 'area': {'center': at, 'radius': radius}}],
                 [f'/tp @s {xyz(at)}'], hints=hints)


def with_calls(enter, call):
    """Orders first, then the call that goes with them."""
    def f(s, q, id):
        e = enter(s, q, id) if callable(enter) else list(enter)
        return e + (s.call(f'{q}/{id}', call) if call else [])
    return f


def fight(objective, squads, name, call=None, enter=(), log=None, hints=(), ground=True):
    """Squads are (position, count, guns, skins, spread, health, who)."""
    rows = [(*s, *[None] * (7 - len(s))) for s in squads]

    def make(s, q, id):
        orders, triggers, solve = [], [], []
        for i, (at, n, guns, skins, spread, health, who) in enumerate(rows):
            t = tag(q, f'{id}_{"abcdefgh"[i]}')
            orders.append(cmd(f'streetlife order {t} squad {who or "gangster"} {n} "{guns}" "{skins}" {xyz(at)} {spread or 6}' + (f' {health}' if health else '')))
            triggers.append(custom(f'cleared/{t}'))
            solve += [f'/tp @s {xyz(at)}', 'wait 60', '/effect give @s minecraft:resistance 60 4 true', f'/execute as @e[tag={t}] run damage @s 1000 minecraft:player_attack by @p', 'wait 5']
        one = [dict(t) for t in triggers]
        objectives = objective if isinstance(objective, list) else [objective] if len(rows) == 1 else [
            (f'{objective[0]} ({i + 1}/{len(rows)})', f'{objective[1]} ({i + 1}/{len(rows)})') for i in range(len(rows))]
        return stage(objectives, log, with_calls(lambda *a: orders + list(enter), call), [(name, r[0], int((r[4] or 6) + 10), '#E05A47', 'event') for r in rows], one, solve, hints=hints)(s, q, id)
    return make


def take(objective, car, at, yaw, name, goal=None, radius=8, call=None, enter=(), log=None, t='car'):
    """Get into a car. With a goal, the car has to be brought there in a later ``bring`` stage."""
    def make(s, q, id):
        me = tag(q, t)
        order = f'streetlife order {me} ' + (f'delivery {car} {xyz(at)} {yaw} {xyz(goal)} {radius}' if goal else f'car {car} {xyz(at)} {yaw}')
        p = pos(at)
        return stage(objective, log, with_calls(lambda *a: [cmd(order), *enter], call), [(name, p)], [custom(f'entered/{me}')],
                     [f'/tp @s {p[0] + 1.7} {p[1]} {p[2]}', 'wait 40', f'enter {me}'], [f'destroyed/{me}'])(s, q, id)
    return make


def bring(objective, goal, name, call=None, enter=(), log=None, t='car', cops_first=False, hints=()):
    def make(s, q, id):
        me = tag(q, t)
        return stage(objective, log, with_calls(enter, call), [(name, goal, 0, '#7FD67A')], [custom(f'delivered/{me}')],
                     [f'/tp @e[tag={me}] {xyz(goal)}'], [f'destroyed/{me}'], hints=hints)(s, q, id)
    return make


def drive(objective, place, name, radius=14, call=None, enter=(), log=None, t=None, hints=()):
    """Reach a place; with ``t``, losing that car on the way fails the mission."""
    at = pos(place)

    def make(s, q, id):
        fails = [f'destroyed/{tag(q, t)}'] if t else []
        return stage(objective, log, with_calls(enter, call), [(name, at)], [{'type': 'area_entered', 'area': {'center': at, 'radius': radius}}], [f'/tp @s {xyz(at)}'], fails, hints=hints)(s, q, id)
    return make


def lose_cops(stars, call=None, enter=(), log=None, t=None, objective=('Schüttle die Polizei ab', 'Lose the cops')):
    def make(s, q, id):
        fails = [f'destroyed/{tag(q, t)}'] if t else []
        return stage(objective, log, with_calls([cmd(f'streetlife wanted @s atleast {stars}'), *enter], call), None, [custom('wanted_cleared')],
                     ['wait 25', '/streetlife wanted @s set 0'], fails, hints=[
                ('Bleib außer Sicht, dann blinken die Sterne und verschwinden. Umlackieren in einer Werkstatt hilft sofort.',
                 'Stay out of sight: the stars flash and then go. A respray at a workshop helps at once.'),
                ('Dein Anwalt am Handy regelt bis zu drei Sterne. Er ist nicht billig.', 'The lawyer on your phone settles up to three stars. He is not cheap.')])(s, q, id)
    return make


def hold(objective, at, radius, seconds, label, name, call=None, enter=(), log=None):
    def make(s, q, id):
        t = tag(q, id)
        return stage(objective, log, with_calls([cmd(f'streetlife order {t} hold {xyz(at)} {radius} {seconds} streetlife.hold.{label}'), *enter], call),
                     [(name, at, radius)], [custom(f'held/{t}')], [f'/tp @s {xyz(at)}', '/effect give @s minecraft:resistance 120 4 true', f'wait {seconds * 20 + 40}'])(s, q, id)
    return make


def chase(objective, car, route, gun, name, call=None, enter=(), log=None, t='target'):
    """Destroy a car that drives a route."""
    def make(s, q, id):
        me = tag(q, t)
        x, z = ROUTES[route]['points'][0]
        at = [x, ROUTES[route]['y'], z]
        return stage(objective, log, with_calls([cmd(f'streetlife order {me} getaway {car} {route} {gun}'), *enter], call),
                     [(name, at, 40, '#E05A47', 'event'), (name, {'nearest': {'type': 'streetlife:car', 'tag': me}, 'range': 200}, 0, '#E05A47')], [custom(f'destroyed/{me}')],
                     [f'/tp @s {xyz(at)}', 'wait 40', f'/execute as @e[tag={me}] run damage @s 1000 minecraft:explosion', 'wait 5'], [f'escaped/{me}'],
                     hints=[('Ramme den Wagen oder schieß auf ihn. Er fährt immer dieselbe Runde.', 'Ram the car or shoot at it. It always drives the same loop.')])(s, q, id)
    return make


def buy(objective, shop, place, name, call=None, enter=(), log=None, hints=()):
    return stage(objective, log, with_calls(enter, call) if call else enter, [(name, place)], [custom(f'shopped/{shop}')],
                 [f'/storybound debug trigger fire streetlife:shopped/{shop} @s'], hints=hints)


def then(next, make):
    """Goes on at another stage than the one below."""
    def f(s, q, id):
        return {**make(s, q, id), 'next': next}
    return f


def read(objective, doc, enter=(), log=None):
    return stage(objective, log, enter, None, [{'type': 'document_read', 'document': rid(doc)}], [f'/storybound document mark_read @s {rid(doc)}'])


def race(objective, points, seconds, name, start_call=None, enter=(), log=None):
    """Checkpoints in order against the clock: one stage each."""
    out = []
    for i, p in enumerate(points):
        def make(s, q, id, i=i, p=p):
            t = tag(q, 'clock')
            e = [cmd(f'streetlife order {t} timer {seconds} streetlife.timer'), *enter] if i == 0 else [sound('star', 1.2)]
            label = (f'{objective[0]} ({i + 1}/{len(points)})', f'{objective[1]} ({i + 1}/{len(points)})')
            return stage(label, log if i == 0 else None, with_calls(e, start_call if i == 0 else None), [(name, p, 0, '#F2B632')],
                         [{'type': 'area_entered', 'area': {'center': pos(p), 'radius': 13}}], [f'/tp @s {xyz(p)}'], [f'timeout/{t}'])(s, q, id)
        out.append(make)
    return out
