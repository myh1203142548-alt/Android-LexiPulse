#!/usr/bin/env python3
"""
Build the 100% offline SQLite seed database (vocab_seed.db) for 词脉 · LexiPulse
from MIT-licensed skywind3000/ECDICT raw files.

Generates:
  - app/src/main/assets/vocab_seed.db
  - app/src/main/assets/ECDICT_LICENSE.txt
"""

from __future__ import annotations

import csv
import json
import math
import os
import re
import sqlite3
import sys
import urllib.request
from collections import defaultdict
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, List, Optional, Set, Tuple

ROOT_DIR = Path(__file__).resolve().parent.parent
CACHE_DIR = Path(__file__).resolve().parent / ".cache"
ASSETS_DIR = ROOT_DIR / "app" / "src" / "main" / "assets"
DB_PATH = ASSETS_DIR / "vocab_seed.db"
LICENSE_OUT_PATH = ASSETS_DIR / "ECDICT_LICENSE.txt"

SOURCES = {
    "ecdict.csv": "https://raw.githubusercontent.com/skywind3000/ECDICT/master/ecdict.csv",
    "wordroot.txt": "https://raw.githubusercontent.com/skywind3000/ECDICT/master/wordroot.txt",
    "resemble.txt": "https://raw.githubusercontent.com/skywind3000/ECDICT/master/resemble.txt",
    "LICENSE": "https://raw.githubusercontent.com/skywind3000/ECDICT/master/LICENSE",
}

HEADWORD_RE = re.compile(r"^[A-Za-z](?:[A-Za-z\-']*[A-Za-z])?$")
POS_LINE_RE = re.compile(r"^(n|v|vt|vi|adj|a|adv|ad|prep|conj|pron|num|art|int|aux|modal|det)\.\s*(.+)$", re.I)

# Curated Chinese glosses for 160+ high-yield Latin & Greek roots and affixes
ROOT_ZH_GLOSS: Dict[str, str] = {
    # Roots
    "act": "做、行动、驱动",
    "ag": "做、行动、代理",
    "alt": "高、改变、另一",
    "am": "爱、友好",
    "anim": "生命、精神、气息",
    "ann": "年",
    "enn": "年",
    "apt": "适应、合适",
    "ept": "适应、能力",
    "aqu": "水",
    "arch": "统治、首要、古老",
    "art": "技艺、技巧",
    "ast": "星",
    "astr": "星",
    "aud": "听、听觉",
    "aug": "增加、扩大",
    "auto": "自我、自动",
    "bar": "横木、阻碍、重",
    "bas": "基础、低",
    "bat": "打、击",
    "bell": "战争",
    "bio": "生命、生物",
    "brev": "短",
    "cad": "落下、发生",
    "cas": "落下、偶然",
    "cid": "落下、切、杀",
    "cand": "白、发光、坦诚",
    "cap": "抓、容纳、头",
    "capt": "抓、拿",
    "cept": "拿、接受",
    "cip": "拿、抓",
    "ceive": "拿、接收",
    "card": "心",
    "cord": "心、一致",
    "carn": "肉、肉体",
    "ced": "走、让步",
    "ceed": "走、前进",
    "cess": "走、让步",
    "celer": "快、加速",
    "cent": "百、分",
    "centr": "中心",
    "cern": "区分、辨别",
    "cert": "确定、辨别",
    "chron": "时间",
    "cide": "切、杀",
    "cis": "切、割",
    "cit": "唤起、引用",
    "civ": "公民、城市",
    "claim": "呼喊、宣称",
    "clam": "呼喊",
    "clin": "倾斜、弯",
    "clud": "关闭",
    "clus": "关闭",
    "cogn": "知道、认识",
    "corp": "身体、团体",
    "cosm": "宇宙、秩序",
    "cre": "生长、创造",
    "creas": "增长",
    "cred": "相信、信任",
    "cruc": "十字、关键",
    "cult": "耕作、培养",
    "cur": "关心、跑",
    "curr": "跑、流",
    "curs": "跑",
    "dem": "人民",
    "dic": "说、命令",
    "dict": "说、宣称",
    "doc": "教、学问",
    "doct": "教",
    "don": "给予",
    "dot": "给予",
    "duc": "引导、带来",
    "duct": "引导、传导",
    "dur": "持久、坚硬",
    "dyn": "力量、动态",
    "equ": "相等、公平",
    "err": "漫游、犯错",
    "ess": "存在、本质",
    "fac": "做、制造",
    "fact": "做、事实",
    "fect": "做、影响",
    "fic": "做、形成",
    "fail": "失败、缺少",
    "fall": "欺骗、犯错",
    "fals": "假、错",
    "fer": "带来、承载",
    "fess": "说、承认",
    "fid": "相信、忠诚",
    "fig": "塑造、形状",
    "fin": "结束、界限",
    "firm": "坚定、稳固",
    "fix": "固定",
    "flect": "弯曲",
    "flex": "弯曲",
    "flu": "流动",
    "flux": "流动",
    "form": "形状、形成",
    "fort": "强壮、力量",
    "frag": "碎、破",
    "fract": "打碎",
    "fug": "逃离",
    "fund": "基础、底部",
    "fus": "流、倾倒、融合",
    "gen": "产生、种族",
    "geo": "地球、土地",
    "gest": "携带、表现",
    "gnos": "知道",
    "grad": "步、级",
    "gress": "走、前进",
    "gram": "写、画、记录",
    "graph": "写、画、记录",
    "grat": "感激、喜悦",
    "grav": "重",
    "greg": "群、集合",
    "hab": "拥有、居住",
    "hibit": "拿住、展示",
    "her": "黏附、继承",
    "hes": "黏附",
    "hom": "人、人类",
    "homo": "相同",
    "hosp": "客人、招待",
    "hum": "土地、谦卑、人",
    "hydr": "水",
    "ident": "相同",
    "it": "走",
    "ject": "投、掷",
    "join": "连接",
    "junct": "连接",
    "jud": "判断",
    "jur": "法律、发誓",
    "just": "公正、法律",
    "labor": "劳动",
    "laps": "滑落",
    "lat": "携带、宽广",
    "lect": "选择、收集、读",
    "leg": "法律、选择、读",
    "lev": "轻、举起",
    "liber": "自由",
    "lig": "绑、连接",
    "limin": "门槛、界限",
    "liter": "文字、字母",
    "loc": "地方、位置",
    "log": "说话、学科、逻辑",
    "loqu": "说话",
    "locut": "说话",
    "luc": "光、明亮",
    "lum": "光",
    "lud": "玩、戏剧",
    "lus": "玩、欺骗",
    "magn": "大",
    "man": "手、停留",
    "manu": "手",
    "mand": "命令、委托",
    "mar": "海",
    "mark": "记号",
    "mater": "母亲",
    "matr": "母亲",
    "medi": "中间",
    "mem": "记忆",
    "ment": "心智、思考",
    "merg": "沉、没",
    "mers": "沉、没",
    "meter": "测量",
    "metr": "测量",
    "migr": "迁移",
    "min": "小、突出",
    "mir": "惊奇、看",
    "mis": "送、错",
    "mit": "送、派、放",
    "miss": "送、派、错过",
    "mob": "动",
    "mot": "动",
    "mov": "动",
    "mod": "方式、尺度、适度",
    "mon": "警告、提醒、单一",
    "morph": "形状、形态",
    "mort": "死亡",
    "mount": "上升、山",
    "mut": "改变",
    "nat": "出生、自然",
    "nav": "船、航行",
    "neg": "否定",
    "nom": "名字、规律",
    "norm": "标准、规范",
    "not": "知道、标记",
    "nounc": "报告、宣布",
    "nov": "新",
    "numer": "数字",
    "nunci": "报告、宣布",
    "nutri": "营养",
    "opt": "选择、视力",
    "ord": "顺序、命令",
    "ori": "升起、起源",
    "par": "准备、相等、显现",
    "part": "部分、分开",
    "pass": "通过、感受",
    "path": "感受、痛苦、疾病",
    "patr": "父亲、祖国",
    "ped": "脚、儿童",
    "pel": "推、驱赶",
    "puls": "推、跳动",
    "pend": "悬挂、称重、花费",
    "pens": "悬挂、思考、花费",
    "per": "尝试、经历",
    "pet": "追求、请求",
    "phon": "声音",
    "phot": "光",
    "phys": "自然、身体",
    "plac": "使平静、取悦",
    "plan": "平、计划",
    "ple": "装满",
    "plen": "满",
    "plet": "满",
    "plic": "折叠、倍",
    "ply": "折叠、应用",
    "plex": "折叠、交织",
    "point": "点、指",
    "pol": "城市、政治、极",
    "pon": "放置",
    "pos": "放置",
    "popul": "人民",
    "port": "运送、携带、港口",
    "pot": "能力、有力",
    "prehend": "抓住",
    "prehens": "抓住",
    "press": "压、迫",
    "prim": "第一、首要",
    "priv": "私人、剥夺",
    "prob": "测试、证明、诚实",
    "prov": "证明",
    "psych": "心理、精神",
    "publ": "公众",
    "punct": "点、刺",
    "put": "认为、计算",
    "quer": "询问、寻求",
    "quest": "询问、寻求",
    "quir": "询问、获得",
    "quis": "寻求",
    "rad": "根、射线",
    "range": "排列、范围",
    "rat": "计算、理性",
    "rect": "直、正",
    "reg": "统治、规则",
    "rid": "笑",
    "ris": "笑",
    "rod": "咬",
    "rog": "询问、要求",
    "rot": "轮、转",
    "rupt": "破、裂",
    "sacr": "神圣",
    "sal": "盐、健康、跳",
    "sanct": "神圣",
    "sat": "足够",
    "scend": "爬、升",
    "sci": "知道、科学",
    "scrib": "写",
    "script": "写",
    "sec": "切、跟随",
    "sect": "切、割",
    "sed": "坐",
    "sid": "坐",
    "sess": "坐",
    "sem": "种子、相同",
    "sen": "老、年长",
    "sens": "感觉、理智",
    "sent": "感觉、同意",
    "sequ": "跟随",
    "secut": "跟随",
    "serv": "服务、保持",
    "sign": "标记、符号",
    "simil": "相似",
    "simul": "同时、相似",
    "sist": "站立、坚持",
    "soci": "同伴、社会",
    "sol": "太阳、单一、安慰",
    "solv": "解开、溶解",
    "solut": "解开、解决",
    "son": "声音",
    "soph": "智慧",
    "spec": "看",
    "spect": "看、观察",
    "spic": "看",
    "sper": "希望",
    "spir": "呼吸、精神",
    "spond": "承诺、回应",
    "spons": "承诺",
    "st": "站立",
    "sta": "站立、停留",
    "stat": "站立、状态",
    "stitut": "建立、放置",
    "strain": "拉紧",
    "strict": "拉紧、严格",
    "string": "拉紧",
    "struct": "建造、结构",
    "sum": "拿取、总计",
    "sumpt": "拿取、消耗",
    "surg": "升起",
    "tact": "接触",
    "tag": "接触",
    "tang": "接触",
    "tain": "握住、保持",
    "ten": "握住、保持",
    "tent": "握住、伸展",
    "techn": "技术、工艺",
    "tele": "远",
    "tempor": "时间",
    "tend": "伸展、趋向",
    "tens": "伸展、紧张",
    "term": "界限、术语、期",
    "terr": "土地、恐惧",
    "test": "测试、见证",
    "text": "编织、文本",
    "the": "神、放",
    "therm": "热",
    "tort": "扭曲",
    "tract": "拉、引、拖",
    "trad": "交付、传递",
    "tribut": "给予、分配",
    "trud": "推、闯",
    "trus": "推",
    "turb": "搅动、混乱",
    "ultim": "最后",
    "uni": "单一、联合",
    "urb": "城市",
    "us": "使用",
    "ut": "使用",
    "vac": "空",
    "vad": "走",
    "vas": "走",
    "val": "价值、强壮",
    "vail": "价值、有效",
    "var": "变化",
    "ven": "来",
    "vent": "来、风",
    "ver": "真实",
    "verb": "词、言",
    "vers": "转、改变",
    "vert": "转、向",
    "vest": "穿衣、投资",
    "vi": "路",
    "via": "路",
    "vic": "改变、代替",
    "vict": "征服、胜利",
    "vinc": "征服",
    "vid": "看",
    "vis": "看、视",
    "vig": "活力",
    "vit": "生命",
    "viv": "活、生命",
    "voc": "声音、喊",
    "vok": "喊、召唤",
    "vol": "意愿、卷、飞",
    "volv": "卷、转",
    "volut": "卷、转",
    # Prefixes
    "a-": "不、无、向、处于…",
    "ab-": "离开、偏离",
    "abs-": "离开、消除",
    "ad-": "向、加强",
    "amphi-": "两、双",
    "an-": "无、不",
    "ante-": "在…之前",
    "anti-": "反对、抗",
    "auto-": "自我、自动",
    "be-": "使…、在…旁",
    "bene-": "好、善",
    "bi-": "二、双",
    "circum-": "环绕、周围",
    "co-": "共同、一起",
    "col-": "共同、一起",
    "com-": "共同、完全",
    "con-": "共同、加强",
    "contra-": "反对、相对",
    "counter-": "反对、相对",
    "de-": "向下、去除、否定",
    "di-": "二、分开",
    "dia-": "穿过、对话",
    "dis-": "分开、否定、解除",
    "e-": "向外、出",
    "ef-": "向外、加强",
    "em-": "进入、使…",
    "en-": "进入、使成为",
    "epi-": "在…上、在…旁",
    "ex-": "向外、前任",
    "extra-": "超过、以外",
    "fore-": "预先、在前",
    "hyper-": "超过、过度",
    "il-": "不、非、向内",
    "im-": "不、向内、使…",
    "in-": "不、向内",
    "inter-": "在…之间、相互",
    "intra-": "在…内部",
    "intro-": "向内",
    "ir-": "不、向内",
    "mal-": "坏、恶",
    "micro-": "微、小",
    "mid-": "中间",
    "mis-": "错误、坏",
    "mono-": "单一",
    "multi-": "多",
    "non-": "非、不",
    "ob-": "朝向、反对",
    "out-": "超过、向外",
    "over-": "过度、在…之上",
    "para-": "旁边、辅助、类似",
    "per-": "穿过、完全",
    "poly-": "多",
    "post-": "在…之后",
    "pre-": "在…之前、预先",
    "pro-": "向前、支持",
    "re-": "再次、向后、相反",
    "retro-": "向后、追溯",
    "se-": "分开、离开",
    "semi-": "半",
    "sub-": "在…之下、次级",
    "super-": "超级、在…之上",
    "sur-": "超过、在…上",
    "sym-": "共同、相同",
    "syn-": "共同、一起",
    "tele-": "远距离",
    "trans-": "跨越、转移、改变",
    "tri-": "三",
    "ultra-": "极度、超过",
    "un-": "不、相反动作",
    "under-": "在…之下、不足",
    "uni-": "单一",
    # Suffixes
    "-able": "adj. 可…的、易…的",
    "-ible": "adj. 可…的、能…的",
    "-al": "adj./n. …的；行为/人",
    "-ance": "n. 性质、状态、行为",
    "-ence": "n. 性质、状态、行为",
    "-ant": "adj./n. …的；…者/物",
    "-ent": "adj./n. …的；…者/物",
    "-ary": "adj./n. 与…有关的；场所",
    "-ate": "v./adj./n. 使…；具…性质的",
    "-ation": "n. 行为、过程、结果",
    "-dom": "n. 领域、状态",
    "-ed": "adj. 感到…的、已…的",
    "-en": "v./adj. 使成为；…制的",
    "-er": "n. …的人/物",
    "-or": "n. …的人/物",
    "-ery": "n. 场所、行为、总称",
    "-ese": "adj./n. …地方的/人/语",
    "-ess": "n. 女性、雌性",
    "-ful": "adj. 充满…的、富有…的",
    "-fy": "v. 使…化",
    "-ify": "v. 使…化",
    "-hood": "n. 时期、身份、状态",
    "-ic": "adj. …的、与…相关的",
    "-ical": "adj. …的、具有…性质的",
    "-ice": "n. 行为、性质",
    "-ing": "adj./n. 令人…的；行为",
    "-ion": "n. 动作、状态、结果",
    "-ish": "adj. 略带…的、似…的",
    "-ism": "n. 主义、学说、状态",
    "-ist": "n. 专家、信奉者",
    "-ity": "n. 性质、程度、状态",
    "-ty": "n. 性质、状态",
    "-ive": "adj. 有…倾向的、…的",
    "-ize": "v. 使…化、按…方式处理",
    "-ise": "v. 使…化",
    "-less": "adj. 无…的、缺乏…的",
    "-like": "adj. 像…一样的",
    "-ly": "adv./adj. …地；如…般的",
    "-ment": "n. 行为、结果、机构",
    "-ness": "n. 性质、状态",
    "-ory": "adj./n. 有…作用的；场所",
    "-ous": "adj. 充满…的、具有…特性的",
    "-ship": "n. 关系、身份、技能",
    "-sion": "n. 动作、状态、结果",
    "-tion": "n. 动作、状态、结果",
    "-ward": "adv./adj. 向…的/地",
    "-wise": "adv. 在…方面、以…方式",
    "-y": "adj./n. 多…的；性质",
}


def download_sources() -> None:
    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    for fname, url in SOURCES.items():
        dst = CACHE_DIR / fname
        if dst.exists() and dst.stat().st_size > 100:
            print(f"[cache hit] {fname} ({dst.stat().st_size:,} bytes)")
            continue
        print(f"[downloading] {url} -> {dst}")
        req = urllib.request.Request(url, headers={"User-Agent": "LexiPulse-BuildScript/1.0"})
        with urllib.request.urlopen(req, timeout=120) as resp, open(dst, "wb") as out:
            while True:
                chunk = resp.read(1024 * 256)
                if not chunk:
                    break
                out.write(chunk)
        print(f"[downloaded] {fname} ({dst.stat().st_size:,} bytes)")


def unescape_multiline(text: str) -> str:
    if not text:
        return ""
    return text.replace("\\r\\n", "\n").replace("\\n", "\n").replace("\r\n", "\n").strip()


def clean_translation(raw: str) -> Tuple[str, str, str]:
    """Return (full_cleaned_translation, short_translation, inferred_pos)."""
    text = unescape_multiline(raw)
    if not text:
        return "", "", "other"
    lines = [ln.strip() for ln in text.split("\n") if ln.strip()]
    non_web = [ln for ln in lines if not ln.startswith("[网络]")]
    kept = non_web if non_web else lines
    cleaned = "\n".join(kept)

    inferred_pos = "other"
    short_parts: List[str] = []
    for ln in kept[:2]:
        m = POS_LINE_RE.match(ln)
        pos_prefix = ""
        body = ln
        if m:
            raw_pos = m.group(1).lower()
            pos_norm = {
                "vt": "v",
                "vi": "v",
                "a": "adj",
                "ad": "adv",
                "aux": "v",
                "modal": "v",
                "det": "adj",
            }.get(raw_pos, raw_pos)
            if inferred_pos == "other":
                inferred_pos = pos_norm
            pos_prefix = f"{raw_pos}. "
            body = m.group(2).strip()
        # Take first 2 semicolon/comma clauses of this line
        clauses = [c.strip() for c in re.split(r"[；;]", body) if c.strip()]
        part_body = "；".join(clauses[:2]) if clauses else body
        short_parts.append(pos_prefix + part_body)

    short = " / ".join(short_parts)
    if len(short) > 34:
        # Try just the first line, first 2 clauses
        first = short_parts[0]
        if len(first) > 34:
            # Trim cleanly at comma/semicolon/space
            cut = first[:33]
            for sep in ("；", "，", ",", ";", "、"):
                idx = cut.rfind(sep)
                if idx >= 10:
                    cut = cut[:idx]
                    break
            short = cut.rstrip("；，,;、 ") + "…"
        else:
            short = first
    return cleaned, short, inferred_pos


def clean_definition(raw: str) -> str:
    text = unescape_multiline(raw)
    if not text:
        return ""
    lines = [ln.strip() for ln in text.split("\n") if ln.strip()]
    return "\n".join(lines[:3])


def parse_pos_column(pos_col: str, fallback_pos: str) -> str:
    if pos_col:
        # Format like "n:60/v:40"
        best_pos = None
        best_pct = -1
        for seg in pos_col.split("/"):
            if ":" in seg:
                p, pct_s = seg.split(":", 1)
                try:
                    pct = int(pct_s)
                except ValueError:
                    pct = 0
                if pct > best_pct:
                    best_pct = pct
                    best_pos = p.strip().lower()
        if best_pos:
            mapped = {
                "n": "n",
                "v": "v",
                "a": "adj",
                "j": "adj",
                "adj": "adj",
                "r": "adv",
                "adv": "adv",
                "p": "prep",
                "prep": "prep",
                "c": "conj",
                "conj": "conj",
                "u": "pron",
                "pron": "pron",
                "i": "other",
                "m": "other",
            }.get(best_pos)
            if mapped:
                return mapped
    return fallback_pos


def safe_int(val: str, default: int = 0) -> int:
    try:
        return int(float(val.strip())) if val and val.strip() else default
    except ValueError:
        return default


def compute_freq_score(
    oxford: int, collins: int, bnc: int, frq: int, is_cet4: int, is_cet6: int, is_ky: int
) -> float:
    score = 0.0
    if oxford > 0:
        score += 24.0
    score += max(0, min(5, collins)) * 6.0
    score += (is_cet4 + is_cet6 + is_ky) * 7.5
    if frq > 0:
        score += 42.0 / math.log2(frq + 4.0)
    if bnc > 0:
        score += 34.0 / math.log2(bnc + 4.0)
    # Slight boost for core CET4 entries so foundational words rank in earlier tiers
    if is_cet4:
        score += 4.0
    return round(score, 3)


def load_exam_words(csv_path: Path) -> List[dict]:
    print(f"[parsing] {csv_path}")
    by_lower: Dict[str, dict] = {}
    with open(csv_path, "r", encoding="utf-8", newline="") as f:
        reader = csv.DictReader(f)
        for row in reader:
            raw_tag = (row.get("tag") or "").strip()
            if not raw_tag:
                continue
            tags = set(raw_tag.lower().split())
            is_cet4 = 1 if "cet4" in tags else 0
            is_cet6 = 1 if "cet6" in tags else 0
            is_ky = 1 if "ky" in tags else 0
            if not (is_cet4 or is_cet6 or is_ky):
                continue

            word = (row.get("word") or "").strip()
            if not (2 <= len(word) <= 24) or not HEADWORD_RE.match(word):
                continue
            word_lower = word.lower()

            trans_clean, trans_short, inferred_pos = clean_translation(row.get("translation") or "")
            if not trans_clean or not trans_short:
                continue

            phonetic = (row.get("phonetic") or "").strip()
            definition = clean_definition(row.get("definition") or "")
            pos_primary = parse_pos_column(row.get("pos") or "", inferred_pos)
            collins = safe_int(row.get("collins") or "", 0)
            oxford = 1 if safe_int(row.get("oxford") or "", 0) > 0 else 0
            bnc = safe_int(row.get("bnc") or "", 0)
            frq = safe_int(row.get("frq") or "", 0)
            exchange = (row.get("exchange") or "").strip()

            freq_score = compute_freq_score(oxford, collins, bnc, frq, is_cet4, is_cet6, is_ky)
            richness = (
                (1 if phonetic else 0)
                + (1 if definition else 0)
                + (1 if word == word_lower else 0)
                + is_cet4
                + is_cet6
                + is_ky
                + collins
            )

            existing = by_lower.get(word_lower)
            if existing is not None:
                # Merge exam tags while keeping the richer display entry
                is_cet4 = max(is_cet4, existing["is_cet4"])
                is_cet6 = max(is_cet6, existing["is_cet6"])
                is_ky = max(is_ky, existing["is_ky"])
                freq_score = compute_freq_score(
                    max(oxford, existing["oxford"]),
                    max(collins, existing["collins"]),
                    bnc or existing["bnc"],
                    frq or existing["frq"],
                    is_cet4,
                    is_cet6,
                    is_ky,
                )
                if existing["richness"] >= richness:
                    existing["is_cet4"] = is_cet4
                    existing["is_cet6"] = is_cet6
                    existing["is_ky"] = is_ky
                    existing["freq_score"] = freq_score
                    continue

            by_lower[word_lower] = {
                "word": word,
                "word_lower": word_lower,
                "phonetic": phonetic,
                "translation": trans_clean,
                "translation_short": trans_short,
                "definition": definition,
                "pos_primary": pos_primary,
                "collins": collins,
                "oxford": oxford,
                "bnc": bnc,
                "frq": frq,
                "exchange": exchange,
                "is_cet4": is_cet4,
                "is_cet6": is_cet6,
                "is_ky": is_ky,
                "freq_score": freq_score,
                "richness": richness,
                "primary_root_id": None,
                "synonym_group_id": None,
            }

    words = list(by_lower.values())
    # Assign deterministic IDs sorted by freq_score desc, word_lower asc
    words.sort(key=lambda w: (-w["freq_score"], w["word_lower"]))
    total = len(words)
    for idx, w in enumerate(words, start=1):
        w["id"] = idx
        pct = (idx - 1) / max(1, total)
        if pct < 0.25:
            w["difficulty_tier"] = 1
        elif pct < 0.55:
            w["difficulty_tier"] = 2
        elif pct < 0.80:
            w["difficulty_tier"] = 3
        else:
            w["difficulty_tier"] = 4

    print(
        f"[words loaded] total={total}, "
        f"CET4={sum(w['is_cet4'] for w in words)}, "
        f"CET6={sum(w['is_cet6'] for w in words)}, "
        f"KY={sum(w['is_ky'] for w in words)}"
    )
    return words


def resolve_root_zh(root_key: str, root_text: str, meaning_en: str) -> Tuple[str, bool, str]:
    """Return (meaning_zh, has_curated_zh, compact_display_root)."""
    parts = [p.strip() for p in root_text.split(",") if p.strip()]
    display_root = " / ".join(parts[:2]) if len(parts) > 2 else root_text
    if len(display_root) > 14 and parts:
        display_root = parts[0]

    candidates = [
        root_key.lower(),
        root_text.lower(),
        re.sub(r"\d+$", "", root_key.lower()),
        re.sub(r"\d+$", "", root_text.lower()),
    ]
    for p in parts:
        pl = re.sub(r"\d+$", "", p.lower())
        candidates.append(pl)
        if pl.startswith("-") and len(pl) > 2:
            candidates.append(pl[1:])

    for c in candidates:
        if c in ROOT_ZH_GLOSS:
            return ROOT_ZH_GLOSS[c], True, display_root
    return (meaning_en[:40] if meaning_en else root_text), False, display_root


def load_wordroots(
    wordroot_path: Path, word_by_lower: Dict[str, dict]
) -> Tuple[List[dict], List[Tuple[int, int, int]]]:
    print(f"[parsing] {wordroot_path}")
    with open(wordroot_path, "r", encoding="utf-8") as f:
        raw_roots = json.load(f)

    # First pass: collect exam words matched per root
    root_entries = []
    word_to_roots: Dict[int, List[Tuple[int, int, int]]] = defaultdict(list)

    for root_key, info in raw_roots.items():
        if not isinstance(info, dict):
            continue
        examples = info.get("example") or []
        matched_ids: List[int] = []
        seen_ids: Set[int] = set()
        for ex in examples:
            if not isinstance(ex, str):
                continue
            wl = ex.strip().lower()
            w = word_by_lower.get(wl)
            if w and w["id"] not in seen_ids:
                seen_ids.add(w["id"])
                matched_ids.append(w["id"])

        if len(matched_ids) < 2:
            continue

        root_text = (info.get("root") or re.sub(r"\d+$", "", root_key)).strip()
        root_class_raw = (info.get("class") or "root").strip().lower()
        if "prefix" in root_class_raw:
            root_class = "prefix"
        elif "suffix" in root_class_raw:
            root_class = "suffix"
        else:
            root_class = "root"

        origin = (info.get("origin") or "Latin/Greek").strip()
        meaning_en = (info.get("meaning") or info.get("definition") or "").strip()
        if isinstance(meaning_en, list):
            meaning_en = ", ".join(str(x) for x in meaning_en)
        meaning_zh, has_zh_bool, display_root = resolve_root_zh(root_key, root_text, meaning_en)

        # Priority score for choosing a word's primary root:
        # substantive root > prefix > suffix; curated Chinese gloss > uncurated; moderate cluster size
        has_zh = 1 if has_zh_bool else 0
        class_weight = 30 if root_class == "root" else (18 if root_class == "prefix" else 8)
        len_bonus = min(8, len(re.sub(r"[^a-z]", "", display_root.lower())))
        priority = class_weight + has_zh * 15 + len_bonus

        root_entries.append(
            {
                "root_key": root_key,
                "root_text": display_root,
                "root_class": root_class,
                "origin": origin,
                "meaning_en": meaning_en,
                "meaning_zh": meaning_zh,
                "word_count": len(matched_ids),
                "matched_ids": matched_ids,
                "priority": priority,
            }
        )

    # Sort roots so substantive roots with high coverage get lower IDs
    root_entries.sort(key=lambda r: (-r["priority"], -r["word_count"], r["root_key"]))
    for rid, r in enumerate(root_entries, start=1):
        r["id"] = rid
        for wid in r["matched_ids"]:
            word_to_roots[wid].append((rid, r["priority"], r["word_count"]))

    mappings: List[Tuple[int, int, int]] = []
    for wid, cand_list in word_to_roots.items():
        # Pick highest priority, then smaller/tighter root family (>=2 words, <=40 words preferred)
        cand_list.sort(key=lambda x: (-x[1], abs(x[2] - 8), x[0]))
        primary_rid = cand_list[0][0]
        for rid, _, _ in cand_list:
            mappings.append((wid, rid, 1 if rid == primary_rid else 0))

    # Update words' primary_root_id
    id_to_word = {w["id"]: w for w in word_by_lower.values()}
    for wid, rid, is_prim in mappings:
        if is_prim:
            id_to_word[wid]["primary_root_id"] = rid

    print(f"[roots loaded] valid_roots={len(root_entries)}, mappings={len(mappings)}")
    return root_entries, mappings


def load_synonyms(
    resemble_path: Path, word_by_lower: Dict[str, dict]
) -> Tuple[List[dict], List[Tuple[int, int, str, str]]]:
    print(f"[parsing] {resemble_path}")
    with open(resemble_path, "r", encoding="utf-8") as f:
        lines = [ln.rstrip("\r\n") for ln in f]

    blocks: List[List[str]] = []
    current: List[str] = []
    for ln in lines:
        if ln.startswith("% "):
            if current:
                blocks.append(current)
            current = [ln]
        elif current:
            current.append(ln)
    if current:
        blocks.append(current)

    groups: List[dict] = []
    members: List[Tuple[int, int, str, str]] = []
    id_to_word = {w["id"]: w for w in word_by_lower.values()}

    for block in blocks:
        header = block[0][2:].strip()
        summary_lines: List[str] = []
        member_notes: Dict[str, str] = {}
        for ln in block[1:]:
            s = ln.strip()
            if not s:
                continue
            if s.startswith("- ") and ":" in s:
                w_part, note_part = s[2:].split(":", 1)
                member_notes[w_part.strip().lower()] = note_part.strip()
            elif not s.startswith("-"):
                summary_lines.append(s)

        matched_members: List[Tuple[int, str, str]] = []
        seen_wids: Set[int] = set()
        # Use header words in order as fallback if note keys differ slightly
        for token in [t.strip() for t in header.split(",") if t.strip()]:
            wl = token.lower()
            w = word_by_lower.get(wl)
            if w and w["id"] not in seen_wids:
                seen_wids.add(w["id"])
                note = member_notes.get(wl, w["translation_short"])
                matched_members.append((w["id"], w["word"], note))

        for wl, note in member_notes.items():
            w = word_by_lower.get(wl)
            if w and w["id"] not in seen_wids:
                seen_wids.add(w["id"])
                matched_members.append((w["id"], w["word"], note))

        if len(matched_members) < 2:
            continue

        gid = len(groups) + 1
        title = " · ".join(m[1] for m in matched_members[:5])
        summary_zh = " ".join(summary_lines).strip()
        if not summary_zh:
            summary_zh = f"辨析 {title} 在语义侧重、语体及搭配上的区别。"

        groups.append(
            {
                "id": gid,
                "title": title,
                "summary_zh": summary_zh,
                "member_count": len(matched_members),
            }
        )
        for wid, wtext, nuance in matched_members:
            members.append((gid, wid, wtext, nuance))
            if id_to_word[wid]["synonym_group_id"] is None:
                id_to_word[wid]["synonym_group_id"] = gid

    print(f"[synonyms loaded] groups={len(groups)}, members={len(members)}")
    return groups, members


def build_scientific_book_order(
    book_name: str,
    book_flag: str,
    words: List[dict],
    root_by_id: Dict[int, dict],
) -> Tuple[List[int], List[dict]]:
    """
    Create scientific learning sequence for a book:
      1. Group by Difficulty Tier (1 -> 4).
      2. Within each tier, cluster words sharing primary_root_id (batches of 2..6),
         interleaving unrooted high-frequency words.
      3. Anti-interference pass: avoid placing same synonym_group_id within 15 items.
      4. Partition into chapters of 25 words with descriptive root-themed titles.
    """
    book_words = [w for w in words if w[book_flag] == 1]
    ordered_ids: List[int] = []
    word_by_id = {w["id"]: w for w in book_words}

    for tier in (1, 2, 3, 4):
        tier_words = [w for w in book_words if w["difficulty_tier"] == tier]
        tier_words.sort(key=lambda w: (-w["freq_score"], w["word_lower"]))

        by_root: Dict[int, List[dict]] = defaultdict(list)
        unrooted: List[dict] = []
        for w in tier_words:
            rid = w["primary_root_id"]
            if rid is not None:
                by_root[rid].append(w)
            else:
                unrooted.append(w)

        # Build morphological clusters (size >= 2 in this tier)
        clusters: List[List[dict]] = []
        singles: List[dict] = list(unrooted)
        for rid, grp in by_root.items():
            if len(grp) >= 2:
                # Split huge suffix clusters into tight chunks of up to 5 words
                for i in range(0, len(grp), 5):
                    chunk = grp[i : i + 5]
                    if len(chunk) >= 2:
                        clusters.append(chunk)
                    else:
                        singles.extend(chunk)
            else:
                singles.extend(grp)

        clusters.sort(
            key=lambda c: (
                0 if (c[0]["primary_root_id"] in root_by_id and root_by_id[c[0]["primary_root_id"]]["root_class"] == "root") else 1,
                -max(x["freq_score"] for x in c),
                c[0]["word_lower"],
            )
        )
        singles.sort(key=lambda w: (-w["freq_score"], w["word_lower"]))

        # Interleave: 1 morphological cluster + ~2 high-frequency singles
        tier_seq: List[dict] = []
        c_idx, s_idx = 0, 0
        while c_idx < len(clusters) or s_idx < len(singles):
            if c_idx < len(clusters) and (s_idx >= len(singles) or len(tier_seq) % 6 < 3):
                tier_seq.extend(clusters[c_idx])
                c_idx += 1
            elif s_idx < len(singles):
                tier_seq.append(singles[s_idx])
                s_idx += 1
                if s_idx < len(singles):
                    tier_seq.append(singles[s_idx])
                    s_idx += 1

        # Anti-interference pass for same synonym_group_id within window of 15
        last_seen_syn: Dict[int, int] = {}
        i = 0
        n = len(tier_seq)
        max_swaps = n * 2
        swaps = 0
        while i < n and swaps < max_swaps:
            sgid = tier_seq[i]["synonym_group_id"]
            if sgid is not None and sgid in last_seen_syn and (i - last_seen_syn[sgid]) < 15:
                # Try pushing it forward to >= 15 positions later
                target = min(n - 1, i + 16)
                # Find a safe swap partner near target
                partner = None
                for j in range(target, min(n, target + 8)):
                    p_sgid = tier_seq[j]["synonym_group_id"]
                    if p_sgid != sgid:
                        partner = j
                        break
                if partner is not None:
                    tier_seq[i], tier_seq[partner] = tier_seq[partner], tier_seq[i]
                    swaps += 1
                    continue
            if sgid is not None:
                last_seen_syn[sgid] = i
            i += 1

        ordered_ids.extend(w["id"] for w in tier_seq)

    # Partition into chapters of 25 words
    chapters: List[dict] = []
    chapter_size = 25
    tier_names = {1: "核心高频", 2: "进阶骨干", 3: "深度拓展", 4: "高阶冲刺"}
    order_col = f"order_{book_name.lower()}"
    chapter_col = f"chapter_{book_name.lower()}"

    for idx in range(0, len(ordered_ids), chapter_size):
        chunk_ids = ordered_ids[idx : idx + chapter_size]
        chap_num = (idx // chapter_size) + 1
        chunk_words = [word_by_id[wid] for wid in chunk_ids]

        # Dominant tier & root in chapter
        tiers = [w["difficulty_tier"] for w in chunk_words]
        dom_tier = max(set(tiers), key=tiers.count)

        root_counts: Dict[int, int] = defaultdict(int)
        for w in chunk_words:
            if w["primary_root_id"] is not None:
                root_counts[w["primary_root_id"]] += 1

        dom_root_label = ""
        if root_counts:
            top_rid = max(root_counts.items(), key=lambda kv: kv[1])[0]
            if root_counts[top_rid] >= 2 and top_rid in root_by_id:
                r = root_by_id[top_rid]
                zh_short = r["meaning_zh"].split("、")[0].split("，")[0]
                dom_root_label = f"{r['root_text']} ({zh_short})"

        tier_label = tier_names[dom_tier]
        if dom_root_label:
            title_zh = f"第 {chap_num} 关 · {tier_label}"
            subtitle_zh = f"词根脉络：{dom_root_label} 等 · {len(chunk_ids)} 词"
        else:
            title_zh = f"第 {chap_num} 关 · {tier_label}"
            subtitle_zh = f"高频语义矩阵 · {len(chunk_ids)} 词"

        chapters.append(
            {
                "book": book_name,
                "chapter_index": chap_num,
                "title_zh": title_zh,
                "subtitle_zh": subtitle_zh,
                "tier": dom_tier,
                "dominant_root": dom_root_label,
                "word_count": len(chunk_ids),
            }
        )

        for pos_offset, wid in enumerate(chunk_ids):
            word_by_id[wid][order_col] = idx + pos_offset + 1
            word_by_id[wid][chapter_col] = chap_num

    print(f"[sequence {book_name}] words={len(ordered_ids)}, chapters={len(chapters)}")
    return ordered_ids, chapters


def levenshtein_bounded(a: str, b: str, max_dist: int = 3) -> int:
    if abs(len(a) - len(b)) > max_dist:
        return max_dist + 1
    if a == b:
        return 0
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a, start=1):
        curr = [i]
        min_row = i
        for j, cb in enumerate(b, start=1):
            cost = 0 if ca == cb else 1
            val = min(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
            curr.append(val)
            if val < min_row:
                min_row = val
        if min_row > max_dist:
            return max_dist + 1
        prev = curr
    return prev[-1]


def build_confusable_pairs(words: List[dict]) -> List[Tuple[int, int, float, str]]:
    """
    Precompute top 6 confusable distractors for EVERY exam word:
      1. Synonym group members (reason='synonym')
      2. Same primary root + same POS (reason='same_root')
      3. Orthographic lookalikes via length + 2-char prefix/suffix bucketing (reason='orthographic')
      4. Same POS + same difficulty tier fallback (reason='same_tier')
    """
    print("[computing confusable pairs] ...")
    by_syn: Dict[int, List[dict]] = defaultdict(list)
    by_root: Dict[int, List[dict]] = defaultdict(list)
    by_prefix: Dict[Tuple[int, str], List[dict]] = defaultdict(list)
    by_suffix: Dict[Tuple[int, str], List[dict]] = defaultdict(list)
    by_pos_tier: Dict[Tuple[str, int], List[dict]] = defaultdict(list)
    by_tier: Dict[int, List[dict]] = defaultdict(list)

    for w in words:
        if w["synonym_group_id"] is not None:
            by_syn[w["synonym_group_id"]].append(w)
        if w["primary_root_id"] is not None:
            by_root[w["primary_root_id"]].append(w)
        wl = w["word_lower"]
        l = len(wl)
        if l >= 2:
            for dl in (-1, 0, 1):
                by_prefix[(l + dl, wl[:2])].append(w)
                by_suffix[(l + dl, wl[-2:])].append(w)
        by_pos_tier[(w["pos_primary"], w["difficulty_tier"])].append(w)
        by_tier[w["difficulty_tier"]].append(w)

    pairs: List[Tuple[int, int, float, str]] = []
    for idx, w in enumerate(words):
        wid = w["id"]
        wl = w["word_lower"]
        pos = w["pos_primary"]
        tier = w["difficulty_tier"]
        chosen: Dict[int, Tuple[float, str]] = {}

        # 1. Synonyms
        sgid = w["synonym_group_id"]
        if sgid is not None:
            for other in by_syn[sgid]:
                oid = other["id"]
                if oid != wid:
                    score = 95.0 + (5.0 if other["pos_primary"] == pos else 0.0)
                    chosen[oid] = (score, "synonym")

        # 2. Same primary root
        rid = w["primary_root_id"]
        if rid is not None:
            for other in by_root[rid]:
                oid = other["id"]
                if oid != wid and oid not in chosen:
                    if other["pos_primary"] == pos or len(chosen) < 4:
                        score = 72.0 + (12.0 if other["pos_primary"] == pos else 0.0)
                        chosen[oid] = (score, "same_root")
                        if len(chosen) >= 10:
                            break

        # 3. Orthographic lookalikes
        if len(wl) >= 3:
            ortho_cands: Dict[int, dict] = {}
            for o in by_prefix.get((len(wl), wl[:2]), [])[:35]:
                ortho_cands[o["id"]] = o
            for o in by_suffix.get((len(wl), wl[-2:]), [])[:35]:
                ortho_cands[o["id"]] = o
            ortho_scored: List[Tuple[float, int]] = []
            for oid, other in ortho_cands.items():
                if oid == wid or oid in chosen:
                    continue
                dist = levenshtein_bounded(wl, other["word_lower"], max_dist=3)
                if dist <= 3:
                    s = (4 - dist) * 18.0 + (10.0 if other["pos_primary"] == pos else 0.0)
                    ortho_scored.append((s, oid))
            ortho_scored.sort(reverse=True)
            for s, oid in ortho_scored[:4]:
                chosen[oid] = (s, "orthographic")

        # 4. Deterministic fallback so every word has at least 6 distractors
        if len(chosen) < 6:
            pool = by_pos_tier.get((pos, tier), [])
            if len(pool) < 8:
                pool = by_tier.get(tier, words)
            pool_len = len(pool)
            step = max(1, pool_len // 17)
            cursor = (idx * 7 + 3) % pool_len
            attempts = 0
            while len(chosen) < 6 and attempts < min(pool_len, 40):
                cand = pool[cursor]
                cid = cand["id"]
                if cid != wid and cid not in chosen:
                    # Avoid identical short translations
                    if cand["translation_short"] != w["translation_short"]:
                        chosen[cid] = (25.0 if cand["pos_primary"] == pos else 15.0, "same_tier")
                cursor = (cursor + step) % pool_len
                attempts += 1

        # Absolute safety fallback across whole corpus
        if len(chosen) < 6:
            cursor = (idx * 13 + 5) % len(words)
            while len(chosen) < 6:
                cand = words[cursor]
                if cand["id"] != wid and cand["id"] not in chosen:
                    chosen[cand["id"]] = (10.0, "same_tier")
                cursor = (cursor + 1) % len(words)

        top6 = sorted(chosen.items(), key=lambda kv: (-kv[1][0], kv[0]))[:6]
        for cid, (score, reason) in top6:
            pairs.append((wid, cid, round(score, 2), reason))

    print(f"[confusable pairs] total_rows={len(pairs)} (avg {len(pairs)/len(words):.2f}/word)")
    return pairs


def write_sqlite(
    words: List[dict],
    roots: List[dict],
    root_mappings: List[Tuple[int, int, int]],
    syn_groups: List[dict],
    syn_members: List[Tuple[int, int, str, str]],
    chapters: List[dict],
    confusable_pairs: List[Tuple[int, int, float, str]],
) -> None:
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    tmp_db = DB_PATH.with_suffix(".db.tmp")
    if tmp_db.exists():
        tmp_db.unlink()

    conn = sqlite3.connect(str(tmp_db))
    cur = conn.cursor()
    cur.execute("PRAGMA journal_mode = DELETE;")
    cur.execute("PRAGMA synchronous = OFF;")

    cur.executescript(
        """
        CREATE TABLE meta (
            key TEXT PRIMARY KEY,
            value TEXT NOT NULL
        );

        CREATE TABLE words (
            id INTEGER PRIMARY KEY,
            word TEXT NOT NULL,
            word_lower TEXT NOT NULL UNIQUE,
            phonetic TEXT NOT NULL,
            translation TEXT NOT NULL,
            translation_short TEXT NOT NULL,
            definition TEXT NOT NULL,
            pos_primary TEXT NOT NULL,
            collins INTEGER NOT NULL,
            oxford INTEGER NOT NULL,
            bnc INTEGER NOT NULL,
            frq INTEGER NOT NULL,
            exchange TEXT NOT NULL,
            is_cet4 INTEGER NOT NULL,
            is_cet6 INTEGER NOT NULL,
            is_ky INTEGER NOT NULL,
            freq_score REAL NOT NULL,
            difficulty_tier INTEGER NOT NULL,
            primary_root_id INTEGER,
            synonym_group_id INTEGER,
            order_cet4 INTEGER,
            order_cet6 INTEGER,
            order_ky INTEGER,
            chapter_cet4 INTEGER,
            chapter_cet6 INTEGER,
            chapter_ky INTEGER
        );

        CREATE TABLE word_roots (
            id INTEGER PRIMARY KEY,
            root_key TEXT NOT NULL UNIQUE,
            root_text TEXT NOT NULL,
            root_class TEXT NOT NULL,
            origin TEXT NOT NULL,
            meaning_en TEXT NOT NULL,
            meaning_zh TEXT NOT NULL,
            word_count INTEGER NOT NULL
        );

        CREATE TABLE word_root_map (
            word_id INTEGER NOT NULL,
            root_id INTEGER NOT NULL,
            is_primary INTEGER NOT NULL,
            PRIMARY KEY (word_id, root_id)
        );

        CREATE TABLE synonym_groups (
            id INTEGER PRIMARY KEY,
            title TEXT NOT NULL,
            summary_zh TEXT NOT NULL,
            member_count INTEGER NOT NULL
        );

        CREATE TABLE synonym_members (
            group_id INTEGER NOT NULL,
            word_id INTEGER NOT NULL,
            word_text TEXT NOT NULL,
            nuance_zh TEXT NOT NULL,
            PRIMARY KEY (group_id, word_id)
        );

        CREATE TABLE book_chapters (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            book TEXT NOT NULL,
            chapter_index INTEGER NOT NULL,
            title_zh TEXT NOT NULL,
            subtitle_zh TEXT NOT NULL,
            tier INTEGER NOT NULL,
            dominant_root TEXT NOT NULL,
            word_count INTEGER NOT NULL,
            UNIQUE (book, chapter_index)
        );

        CREATE TABLE confusable_pairs (
            word_id INTEGER NOT NULL,
            confusable_word_id INTEGER NOT NULL,
            score REAL NOT NULL,
            reason TEXT NOT NULL,
            PRIMARY KEY (word_id, confusable_word_id)
        );
        """
    )

    cur.executemany(
        """
        INSERT INTO words (
            id, word, word_lower, phonetic, translation, translation_short, definition,
            pos_primary, collins, oxford, bnc, frq, exchange,
            is_cet4, is_cet6, is_ky, freq_score, difficulty_tier,
            primary_root_id, synonym_group_id,
            order_cet4, order_cet6, order_ky,
            chapter_cet4, chapter_cet6, chapter_ky
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """,
        [
            (
                w["id"],
                w["word"],
                w["word_lower"],
                w["phonetic"],
                w["translation"],
                w["translation_short"],
                w["definition"],
                w["pos_primary"],
                w["collins"],
                w["oxford"],
                w["bnc"],
                w["frq"],
                w["exchange"],
                w["is_cet4"],
                w["is_cet6"],
                w["is_ky"],
                w["freq_score"],
                w["difficulty_tier"],
                w["primary_root_id"],
                w["synonym_group_id"],
                w.get("order_cet4"),
                w.get("order_cet6"),
                w.get("order_ky"),
                w.get("chapter_cet4"),
                w.get("chapter_cet6"),
                w.get("chapter_ky"),
            )
            for w in words
        ],
    )

    cur.executemany(
        """
        INSERT INTO word_roots (id, root_key, root_text, root_class, origin, meaning_en, meaning_zh, word_count)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        """,
        [
            (
                r["id"],
                r["root_key"],
                r["root_text"],
                r["root_class"],
                r["origin"],
                r["meaning_en"],
                r["meaning_zh"],
                r["word_count"],
            )
            for r in roots
        ],
    )

    cur.executemany(
        "INSERT INTO word_root_map (word_id, root_id, is_primary) VALUES (?, ?, ?)",
        root_mappings,
    )

    cur.executemany(
        "INSERT INTO synonym_groups (id, title, summary_zh, member_count) VALUES (?, ?, ?, ?)",
        [(g["id"], g["title"], g["summary_zh"], g["member_count"]) for g in syn_groups],
    )

    cur.executemany(
        "INSERT INTO synonym_members (group_id, word_id, word_text, nuance_zh) VALUES (?, ?, ?, ?)",
        syn_members,
    )

    cur.executemany(
        """
        INSERT INTO book_chapters (book, chapter_index, title_zh, subtitle_zh, tier, dominant_root, word_count)
        VALUES (?, ?, ?, ?, ?, ?, ?)
        """,
        [
            (
                c["book"],
                c["chapter_index"],
                c["title_zh"],
                c["subtitle_zh"],
                c["tier"],
                c["dominant_root"],
                c["word_count"],
            )
            for c in chapters
        ],
    )

    cur.executemany(
        "INSERT INTO confusable_pairs (word_id, confusable_word_id, score, reason) VALUES (?, ?, ?, ?)",
        confusable_pairs,
    )

    meta_rows = [
        ("schema_version", "1"),
        ("total_words", str(len(words))),
        ("cet4_count", str(sum(w["is_cet4"] for w in words))),
        ("cet6_count", str(sum(w["is_cet6"] for w in words))),
        ("ky_count", str(sum(w["is_ky"] for w in words))),
        ("root_count", str(len(roots))),
        ("synonym_group_count", str(len(syn_groups))),
        ("built_at", datetime.now(timezone.utc).isoformat()),
    ]
    cur.executemany("INSERT INTO meta (key, value) VALUES (?, ?)", meta_rows)

    cur.executescript(
        """
        CREATE INDEX idx_words_lower ON words(word_lower);
        CREATE INDEX idx_words_cet4 ON words(is_cet4, order_cet4);
        CREATE INDEX idx_words_cet6 ON words(is_cet6, order_cet6);
        CREATE INDEX idx_words_ky ON words(is_ky, order_ky);
        CREATE INDEX idx_words_chap4 ON words(chapter_cet4);
        CREATE INDEX idx_words_chap6 ON words(chapter_cet6);
        CREATE INDEX idx_words_chap_ky ON words(chapter_ky);
        CREATE INDEX idx_words_root ON words(primary_root_id);
        CREATE INDEX idx_words_syn ON words(synonym_group_id);
        CREATE INDEX idx_root_map_root ON word_root_map(root_id);
        CREATE INDEX idx_root_map_word ON word_root_map(word_id);
        CREATE INDEX idx_syn_members_group ON synonym_members(group_id);
        CREATE INDEX idx_confusable_word ON confusable_pairs(word_id, score DESC);
        """
    )

    conn.commit()
    cur.execute("VACUUM;")
    integrity = cur.execute("PRAGMA integrity_check;").fetchone()[0]
    conn.close()

    if integrity != "ok":
        raise RuntimeError(f"SQLite integrity check failed: {integrity}")

    if DB_PATH.exists():
        DB_PATH.unlink()
    tmp_db.replace(DB_PATH)
    size_mb = DB_PATH.stat().st_size / (1024 * 1024)
    print(f"[written] {DB_PATH} ({size_mb:.2f} MB), integrity={integrity}")


def main() -> int:
    download_sources()
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    LICENSE_OUT_PATH.write_text((CACHE_DIR / "LICENSE").read_text(encoding="utf-8"), encoding="utf-8")

    words = load_exam_words(CACHE_DIR / "ecdict.csv")
    word_by_lower = {w["word_lower"]: w for w in words}

    roots, root_mappings = load_wordroots(CACHE_DIR / "wordroot.txt", word_by_lower)
    root_by_id = {r["id"]: r for r in roots}

    syn_groups, syn_members = load_synonyms(CACHE_DIR / "resemble.txt", word_by_lower)

    all_chapters: List[dict] = []
    for book_name, flag in (("CET4", "is_cet4"), ("CET6", "is_cet6"), ("KY", "is_ky")):
        _, chaps = build_scientific_book_order(book_name, flag, words, root_by_id)
        all_chapters.extend(chaps)

    confusable_pairs = build_confusable_pairs(words)
    write_sqlite(words, roots, root_mappings, syn_groups, syn_members, all_chapters, confusable_pairs)

    # Sanity assertion checks
    cet4_n = sum(w["is_cet4"] for w in words)
    cet6_n = sum(w["is_cet6"] for w in words)
    ky_n = sum(w["is_ky"] for w in words)
    assert cet4_n >= 1500 and cet6_n >= 1500 and ky_n >= 1500, "Unexpectedly low exam word count"
    print("SUCCESS: Offline vocabulary seed database built cleanly.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
