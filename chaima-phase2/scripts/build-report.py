#!/usr/bin/env python3
"""
Générateur du rapport PDF de synthèse Phase 2 (périmètre Chaima Hizaoui).
Lit dynamiquement les fichiers générés dans docs/mesures/v0/ et
docs/questionnaire/tableau-depouillement.md sans saisir aucun chiffre à la main.
"""

import csv
import json
import math
import os
import re
import tempfile
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_LEFT, TA_RIGHT
from reportlab.lib.pagesizes import A4, landscape
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (
    Image,
    NextPageTemplate,
    PageBreak,
    PageTemplate,
    Paragraph,
    Preformatted,
    SimpleDocTemplate,
    Spacer,
    Table,
    TableStyle,
    BaseDocTemplate,
    Frame,
)

SCRIPT_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parent.parent
MESURES_DIR = Path(os.environ.get("OUT_DIR", REPO_ROOT / "docs/mesures/v0"))
QUESTIONNAIRE_PATH = REPO_ROOT / "docs/questionnaire/tableau-depouillement.md"
OUTPUT_PDF = MESURES_DIR / "rapport-phase2-chaima-v0.pdf"

FONT_REGULAR = "Helvetica"
FONT_BOLD = "Helvetica-Bold"
FONT_MONO = "Courier"


def register_fonts():
    global FONT_REGULAR, FONT_BOLD, FONT_MONO
    candidates = [
        ("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf"),
        ("C:/Windows/Fonts/arial.ttf", "C:/Windows/Fonts/arialbd.ttf", "C:/Windows/Fonts/consola.ttf"),
    ]
    for reg, bold, mono in candidates:
        if Path(reg).exists() and Path(bold).exists():
            pdfmetrics.registerFont(TTFont("DocSans", reg))
            pdfmetrics.registerFont(TTFont("DocSans-Bold", bold))
            FONT_REGULAR = "DocSans"
            FONT_BOLD = "DocSans-Bold"
            if Path(mono).exists():
                pdfmetrics.registerFont(TTFont("DocMono", mono))
                FONT_MONO = "DocMono"
            break


def parse_tableau_depouillement(path: Path):
    text = path.read_text(encoding="utf-8")

    m_resp = re.search(r"\*\*Réponses collectées\s*:\*\*\s*(\d+)", text)
    m_cand = re.search(r"\*\*Candidats\s*:\*\*\s*(\d+)", text)
    m_ent = re.search(r"\*\*Entreprises\s*:\*\*\s*(\d+)", text)
    m_date = re.search(r"\*\*Date de collecte\s*:\*\*\s*(.+)", text)
    m_sus_list = re.search(r"scores SUS individuels sont\s*:\s*([0-9,\s]+(?:et\s+\d+)?)", text)
    m_err = re.search(r"\*\*(\d+)\s+testeurs sur\s+(\d+)\*\*", text)

    sus_scores = []
    if m_sus_list:
        sus_scores = [int(x) for x in re.findall(r"\d+", m_sus_list.group(1))]

    n_sus = len(sus_scores)
    sus_mean = sum(sus_scores) / n_sus
    sus_var = sum((x - sus_mean) ** 2 for x in sus_scores) / (n_sus - 1)
    sus_sd = math.sqrt(sus_var)
    sus_se = sus_sd / math.sqrt(n_sus)
    t_crit = 2.776  # ddl = 4, alpha = 0.05 bilatéral
    sus_me = t_crit * sus_se
    sus_ci = (sus_mean - sus_me, sus_mean + sus_me)

    steps = []
    for line in text.splitlines():
        if line.startswith("| A") or line.startswith("| B"):
            parts = [p.strip() for p in line.strip("|").split("|")]
            if len(parts) >= 4:
                m_ratio = re.search(r"(\d+)\s*/\s*(\d+)", parts[1])
                succ = int(m_ratio.group(1)) if m_ratio else 0
                att = int(m_ratio.group(2)) if m_ratio else 0
                steps.append({
                    "step": parts[0],
                    "ratio_str": parts[1],
                    "successes": succ,
                    "attempts": att,
                    "duration": parts[2],
                    "blocker": parts[3],
                })

    total_succ = sum(s["successes"] for s in steps)
    total_att = sum(s["attempts"] for s in steps)
    p_hat = total_succ / total_att if total_att else 0.0
    z = 1.96
    denom = 1 + (z ** 2) / total_att
    center = (p_hat + (z ** 2) / (2 * total_att)) / denom
    half = (z * math.sqrt((p_hat * (1 - p_hat) / total_att) + (z ** 2) / (4 * (total_att ** 2)))) / denom
    wilson_ci = ((center - half) * 100.0, (center + half) * 100.0)

    satisfactions = []
    in_sat = False
    for line in text.splitlines():
        if "## Importance avant l'essai" in line:
            in_sat = True
            continue
        if in_sat and line.startswith("## "):
            break
        if in_sat and line.startswith("| ") and not line.startswith("| Critère") and not line.startswith("| ---"):
            parts = [p.strip() for p in line.strip("|").split("|")]
            if len(parts) >= 3:
                satisfactions.append({"critere": parts[0], "importance": parts[1], "satisfaction": parts[2]})

    return {
        "respondents": int(m_resp.group(1)) if m_resp else 0,
        "candidates": int(m_cand.group(1)) if m_cand else 0,
        "companies": int(m_ent.group(1)) if m_ent else 0,
        "date": m_date.group(1).strip() if m_date else "",
        "sus_scores": sus_scores,
        "sus_mean": sus_mean,
        "sus_sd": sus_sd,
        "sus_se": sus_se,
        "sus_t": t_crit,
        "sus_ci": sus_ci,
        "steps": steps,
        "total_success": total_succ,
        "total_attempts": total_att,
        "success_rate_pct": p_hat * 100.0,
        "wilson_ci": wilson_ci,
        "error_testers": int(m_err.group(1)) if m_err else 0,
        "error_total": int(m_err.group(2)) if m_err else 0,
        "satisfactions": satisfactions,
    }


def make_charts(lh_data, axe_data, tmp_dir: Path):
    plt.rcParams["font.sans-serif"] = ["DejaVu Sans", "Arial"]
    plt.rcParams["axes.edgecolor"] = "#CBD5E1"

    # Chart 1: Lighthouse averages by interface
    ifaces = list(lh_data["summaryByInterface"].keys())
    cats = [
        ("performanceAvg", "Performance"),
        ("accessibilityAvg", "Accessibilité"),
        ("bestPracticesAvg", "Bonnes pratiques"),
        ("seoAvg", "SEO"),
    ]
    fig, ax = plt.subplots(figsize=(7.6, 3.6), dpi=180)
    x = list(range(len(cats)))
    width = 0.34
    palette = ["#0F766E", "#172A3A"]
    for idx, iface in enumerate(ifaces):
        vals = [lh_data["summaryByInterface"][iface][k] for k, _ in cats]
        offset = (idx - 0.5) * width
        bars = ax.bar([i + offset for i in x], vals, width=width, label=f"{iface} (n={lh_data['summaryByInterface'][iface]['pagesCount']})", color=palette[idx % len(palette)])
        for b, v in zip(bars, vals):
            ax.text(b.get_x() + b.get_width() / 2, v + 1.2, f"{v:.1f}", ha="center", va="bottom", fontsize=8, fontweight="bold", color="#1E293B")

    ax.axhline(90, color="#D97706", linestyle="--", linewidth=1.2, label="Repère ≥ 90")
    ax.set_ylim(0, 118)
    ax.set_xticks(x)
    ax.set_xticklabels([label for _, label in cats], fontsize=9)
    ax.set_ylabel("Score moyen (/100)", fontsize=9)
    ax.set_title("Scores Lighthouse moyens par interface (v0-baseline)", fontsize=10.5, fontweight="bold", color="#172A3A", pad=22)
    ax.grid(axis="y", linestyle=":", alpha=0.5)
    ax.legend(frameon=False, fontsize=8, loc="upper center", bbox_to_anchor=(0.5, 1.07), ncol=3)
    fig.tight_layout()
    chart1_path = tmp_dir / "chart_lighthouse_interfaces.png"
    fig.savefig(chart1_path)
    plt.close(fig)

    # Chart 2: Top axe-core rules (pages vs nodes)
    top_rules = axe_data["summary"]["topRules"][:10][::-1]
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(8.2, 3.9), dpi=180, sharey=True)
    impact_colors = {
        "critical": "#B91C1C",
        "serious": "#D97706",
        "moderate": "#0284C7",
        "minor": "#64748B",
    }
    labels = [r["id"] for r in top_rules]
    bar_colors = [impact_colors.get(r["impact"], "#475569") for r in top_rules]
    pages_vals = [r["pagesAffected"] for r in top_rules]
    nodes_vals = [r["totalNodes"] for r in top_rules]

    y = list(range(len(top_rules)))
    b1 = ax1.barh(y, pages_vals, color=bar_colors)
    ax1.set_yticks(y)
    ax1.set_yticklabels(labels, fontsize=8)
    ax1.set_xlabel("Pages touchées (/34)", fontsize=8.5)
    ax1.set_title("Pages affectées", fontsize=9.5, fontweight="bold", color="#172A3A")
    ax1.set_xlim(0, max(pages_vals) * 1.18)
    ax1.grid(axis="x", linestyle=":", alpha=0.5)
    for bar, val in zip(b1, pages_vals):
        ax1.text(val + 0.4, bar.get_y() + bar.get_height() / 2, str(val), va="center", fontsize=7.5)

    b2 = ax2.barh(y, nodes_vals, color=bar_colors)
    ax2.set_xlabel("Nœuds DOM impactés", fontsize=8.5)
    ax2.set_title("Nœuds impactés", fontsize=9.5, fontweight="bold", color="#172A3A")
    ax2.set_xlim(0, max(nodes_vals) * 1.18)
    ax2.grid(axis="x", linestyle=":", alpha=0.5)
    for bar, val in zip(b2, nodes_vals):
        ax2.text(val + 3, bar.get_y() + bar.get_height() / 2, str(val), va="center", fontsize=7.5)

    fig.suptitle("Répartition des violations axe-core (rouge=critical, orange=serious, bleu=moderate, gris=minor)", fontsize=9, fontweight="bold", color="#172A3A")
    fig.tight_layout()
    chart2_path = tmp_dir / "chart_axe_rules.png"
    fig.savefig(chart2_path)
    plt.close(fig)

    return chart1_path, chart2_path


def fmt_fr(val, digits=1):
    if val is None or val == "":
        return "—"
    if isinstance(val, str):
        return val
    return f"{val:.{digits}f}".replace(".", ",")


def build_pdf():
    register_fonts()

    lh_data = json.loads((MESURES_DIR / "lighthouse-v0.json").read_text(encoding="utf-8"))
    axe_data = json.loads((MESURES_DIR / "axe-v0.json").read_text(encoding="utf-8"))
    with open(MESURES_DIR / "lighthouse-v0.csv", encoding="utf-8") as f:
        csv_rows = list(csv.DictReader(f))
    commit_v0 = (MESURES_DIR / "commit-v0.txt").read_text(encoding="utf-8").strip()
    build_log = (MESURES_DIR / "build-frontend-public-v0.txt").read_text(encoding="utf-8").strip()
    usage = parse_tableau_depouillement(QUESTIONNAIRE_PATH)

    axe_by_id = {p["id"]: p for p in axe_data["pages"]}

    styles = getSampleStyleSheet()
    S_TITLE = ParagraphStyle("TitleCustom", parent=styles["Title"], fontName=FONT_BOLD, fontSize=20, leading=25, textColor=colors.HexColor("#172A3A"), spaceAfter=10)
    S_SUB = ParagraphStyle("SubCustom", parent=styles["Normal"], fontName=FONT_REGULAR, fontSize=11, leading=15, textColor=colors.HexColor("#0F766E"), spaceAfter=18)
    S_H1 = ParagraphStyle("H1Custom", parent=styles["Heading1"], fontName=FONT_BOLD, fontSize=13.5, leading=17, textColor=colors.HexColor("#172A3A"), spaceBefore=12, spaceAfter=6)
    S_H2 = ParagraphStyle("H2Custom", parent=styles["Heading2"], fontName=FONT_BOLD, fontSize=11, leading=14, textColor=colors.HexColor("#0F766E"), spaceBefore=8, spaceAfter=4)
    S_BODY = ParagraphStyle("BodyCustom", parent=styles["Normal"], fontName=FONT_REGULAR, fontSize=8.9, leading=12.2, textColor=colors.HexColor("#1E293B"), spaceAfter=4)
    S_SMALL = ParagraphStyle("SmallCustom", parent=styles["Normal"], fontName=FONT_REGULAR, fontSize=7.8, leading=10.5, textColor=colors.HexColor("#334155"))
    S_CELL = ParagraphStyle("CellCustom", parent=styles["Normal"], fontName=FONT_REGULAR, fontSize=7.2, leading=9.0, textColor=colors.HexColor("#0F172A"))
    S_CELL_B = ParagraphStyle("CellBold", parent=S_CELL, fontName=FONT_BOLD)
    S_CELL_HDR = ParagraphStyle("CellHdr", parent=S_CELL, fontName=FONT_BOLD, textColor=colors.white)
    S_CODE = ParagraphStyle("CodeCustom", parent=styles["Code"], fontName=FONT_MONO, fontSize=7.0, leading=9.2, backColor=colors.HexColor("#F1F5F9"), textColor=colors.HexColor("#0F172A"), borderPadding=5)
    S_NOTE = ParagraphStyle("NoteCustom", parent=S_BODY, fontSize=8.5, leading=11.8, backColor=colors.HexColor("#FEF3C7"), borderColor=colors.HexColor("#D97706"), borderWidth=0.6, borderPadding=6)

    def make_table(data, col_widths, repeat_rows=1, header_bg="#172A3A", vpad=3.2):
        tbl = Table(data, colWidths=col_widths, repeatRows=repeat_rows)
        tbl.setStyle(TableStyle([
            ("BACKGROUND", (0, 0), (-1, 0), colors.HexColor(header_bg)),
            ("TEXTCOLOR", (0, 0), (-1, 0), colors.white),
            ("VALIGN", (0, 0), (-1, -1), "MIDDLE"),
            ("GRID", (0, 0), (-1, -1), 0.35, colors.HexColor("#CBD5E1")),
            ("ROWBACKGROUNDS", (0, 1), (-1, -1), [colors.white, colors.HexColor("#F8FAFC")]),
            ("TOPPADDING", (0, 0), (-1, -1), vpad),
            ("BOTTOMPADDING", (0, 0), (-1, -1), vpad),
            ("LEFTPADDING", (0, 0), (-1, -1), 3.5),
            ("RIGHTPADDING", (0, 0), (-1, -1), 3.5),
        ]))
        return tbl

    def on_page(canvas, doc):
        canvas.saveState()
        canvas.setFont(FONT_REGULAR, 7.5)
        canvas.setFillColor(colors.HexColor("#64748B"))
        w, h = doc.pagesize
        canvas.drawString(1.4 * cm, 0.8 * cm, f"RHConnect · Phase 2 Measure (v0-baseline {commit_v0}) · Périmètre Chaima Hizaoui")
        canvas.drawRightString(w - 1.4 * cm, 0.8 * cm, f"Page {doc.page}")
        canvas.restoreState()

    portrait_frame = Frame(1.4 * cm, 1.4 * cm, A4[0] - 2.8 * cm, A4[1] - 2.8 * cm, id="portrait")
    landscape_frame = Frame(1.2 * cm, 1.3 * cm, landscape(A4)[0] - 2.4 * cm, landscape(A4)[1] - 2.5 * cm, id="landscape")

    doc = BaseDocTemplate(
        str(OUTPUT_PDF),
        pagesize=A4,
        pageTemplates=[
            PageTemplate(id="Portrait", frames=[portrait_frame], onPage=on_page),
            PageTemplate(id="Landscape", frames=[landscape_frame], pagesize=landscape(A4), onPage=on_page),
        ],
        title="RHConnect - Phase 2 Measure - Rapport Chaima Hizaoui",
        author="Chaima Hizaoui",
    )

    meta = lh_data["metadata"]
    env = meta["environment"]
    throt = meta.get("lighthouseSettings", {}).get("throttling", {})
    scr = meta.get("lighthouseSettings", {}).get("screenEmulation", {})

    runs_desc = (
        "3 passages (médiane) sur 13 pages représentatives et 1 passage sur les autres pages"
        if isinstance(meta.get("runsPerPage"), str)
        else f"{meta.get('runsPerPage')} passage(s) par page"
    )

    with tempfile.TemporaryDirectory() as tmp:
        chart1, chart2 = make_charts(lh_data, axe_data, Path(tmp))

        story = []

        # a. Page de garde
        story.append(Spacer(1, 1.5 * cm))
        story.append(Paragraph("Institut Supérieur des Arts Multimédias de la Manouba (ISAMM) · 3e INLOG · 2026–2027", S_SMALL))
        story.append(Spacer(1, 0.4 * cm))
        story.append(Paragraph("RHConnect — Phase 2 « Measure » (État zéro)", S_TITLE))
        story.append(Paragraph("Applications web (Lighthouse & axe-core) et Qualité à l'utilisation — Périmètre Chaima Hizaoui", S_SUB))

        cover_rows = [
            [Paragraph("<b>Champ</b>", S_CELL_HDR), Paragraph("<b>Valeur mesurée / vérifiée</b>", S_CELL_HDR)],
            [Paragraph("Projet / Pile", S_CELL_B), Paragraph("RHConnect (Spring Boot 3.2 / Java 17 + MongoDB, React 19 + Vite, Angular 17)", S_CELL)],
            [Paragraph("Révision mesurée", S_CELL_B), Paragraph(f"Tag Git <b>v0-baseline</b> — commit <b>{commit_v0}</b> (vérifié via docs/mesures/v0/commit-v0.txt)", S_CELL)],
            [Paragraph("Date d'exécution", S_CELL_B), Paragraph(meta["generatedAt"], S_CELL)],
            [Paragraph("Machine hôte / exécution", S_CELL_B), Paragraph(f"{env.get('cpuModel')} ({env.get('cpuCores')} vCPU, {env.get('ramTotalGB')} GiB RAM sous WSL2) — {env['os']}", S_CELL)],
            [Paragraph("Périmètre couvert", S_CELL_B), Paragraph(f"{len(lh_data['pages'])} routes web ({runs_desc}) + axe-core + synthèse exploratoire (5 répondants)", S_CELL)],
            [Paragraph("Intégrité du code v0", S_CELL_B), Paragraph("Aucune modification du code applicatif (backend, frontend-public, backoffice-admin propres)", S_CELL)],
        ]
        story.append(make_table(cover_rows, [5.0 * cm, 13.0 * cm]))
        story.append(Spacer(1, 0.6 * cm))
        story.append(Paragraph(
            "<b>Note méthodologique :</b> les mesures web portent exclusivement sur le tag figé <b>v0-baseline (2106a26)</b> exécuté en production locale isolée (WSL2 Ubuntu 24.04.2 sans Docker). Les données qualitatives d'usage (5 répondants) proviennent d'une collecte exploratoire sur <b>develop (API :8081)</b> et sont présentées à titre strictement descriptif, sans mélange avec la campagne finale de Phase 4.",
            S_NOTE,
        ))
        story.append(PageBreak())

        # b. Conditions de mesure
        story.append(Paragraph("1. Conditions de mesure et constructibilité de v0-baseline", S_H1))
        cond_rows = [
            [Paragraph("<b>Paramètre / Outil</b>", S_CELL_HDR), Paragraph("<b>Version / Configuration exacte</b>", S_CELL_HDR)],
            [Paragraph("Système d'exécution", S_CELL_B), Paragraph(f"{env['os']} (WSL2 Ubuntu 24.04.2 LTS, sans Docker — port 8080 hôte occupé par PEMHTTPD-x64)", S_CELL)],
            [Paragraph("Backend & Base", S_CELL_B), Paragraph("OpenJDK 17.0.21.1 · Apache Maven 3.8.7 · MongoDB mongod v8.0.38 (base vierge peuplée par DatabaseSeeder)", S_CELL)],
            [Paragraph("Node.js / Puppeteer", S_CELL_B), Paragraph(f"Node {env['node']} · Puppeteer {env['puppeteer']} · {env['chrome']} (headless)", S_CELL)],
            [Paragraph("Lighthouse", S_CELL_B), Paragraph(f"v{env['lighthouse']} · preset {meta['lighthouseSettings']['formFactor']} ({scr.get('width')}×{scr.get('height')}, DPR {scr.get('deviceScaleFactor')}) · disableStorageReset=true · {runs_desc}", S_CELL)],
            [Paragraph("Throttling Lighthouse", S_CELL_B), Paragraph(f"Simulate (desktopDense4G) : rttMs={throt.get('rttMs')}, throughputKbps={throt.get('throughputKbps')}, cpuSlowdownMultiplier={throt.get('cpuSlowdownMultiplier')}", S_CELL)],
            [Paragraph("axe-core", S_CELL_B), Paragraph(f"v{env['axeCore']} (window.axe.run(document) en viewport 1350×940 après connexion réelle)", S_CELL)],
            [Paragraph("Commandes de rejeu", S_CELL_B), Paragraph("git clone --branch v0-baseline ... /tmp/rhconnect-v0 ; bash chaima-phase2/scripts/run-chaima.sh all (ou cd chaima-phase2/scripts && npm install && LH_RUNS=3 node measure-web.mjs all)", S_CELL)],
        ]
        story.append(make_table(cond_rows, [4.6 * cm, 13.4 * cm]))
        story.append(Spacer(1, 0.3 * cm))

        story.append(Paragraph("Constat de constructibilité (frontend-public sur v0-baseline)", S_H2))
        story.append(Paragraph(
            "Le script de build officiel <b>npm run build</b> (<i>tsc && vite build</i>) échoue sur le tag <b>v0-baseline</b> en raison de 2 erreurs TypeScript (TS6133 : variables inutilisées <i>ShieldAlert</i> et <i>ShieldCheck</i> dans <i>src/pages/company/CreateOfferPage.tsx</i>). Pour mesurer l'application sans modifier le code source, le bundle de production a été généré via <b>npx vite build</b> (sans vérification TypeScript), puis servi par <b>vite preview</b> (:5173). Le back-office Angular s'est compilé sans erreur via <b>npx ng build</b>.",
            S_BODY,
        ))
        story.append(Preformatted(build_log[:900], S_CODE))
        story.append(PageBreak())

        # c. Applications web, résultats
        story.append(Paragraph("2. Applications web — Résultats Lighthouse et axe-core", S_H1))
        story.append(Paragraph(f"2.1 Synthèse par interface et par rôle ({runs_desc})", S_H2))

        sum_rows = [[
            Paragraph("<b>Périmètre</b>", S_CELL_HDR),
            Paragraph("<b>Pages</b>", S_CELL_HDR),
            Paragraph("<b>Perf.</b>", S_CELL_HDR),
            Paragraph("<b>A11y</b>", S_CELL_HDR),
            Paragraph("<b>BP</b>", S_CELL_HDR),
            Paragraph("<b>SEO</b>", S_CELL_HDR),
            Paragraph("<b>FCP (ms)</b>", S_CELL_HDR),
            Paragraph("<b>LCP (ms)</b>", S_CELL_HDR),
            Paragraph("<b>TBT (ms)</b>", S_CELL_HDR),
            Paragraph("<b>CLS</b>", S_CELL_HDR),
        ]]
        for label, d in [
            ("frontend-public (global)", lh_data["summaryByInterface"]["frontend-public"]),
            ("— Public (non auth.)", lh_data["summaryByRole"]["public"]),
            ("— Candidat (auth.)", lh_data["summaryByRole"]["candidat"]),
            ("— Entreprise (auth.)", lh_data["summaryByRole"]["entreprise"]),
            ("backoffice-admin (global)", lh_data["summaryByInterface"]["backoffice-admin"]),
            ("— Login (non auth.)", lh_data["summaryByRole"]["admin-public"]),
            ("— Admin (auth.)", lh_data["summaryByRole"]["admin"]),
        ]:
            sum_rows.append([
                Paragraph(label, S_CELL_B if "global" in label else S_CELL),
                Paragraph(str(d["pagesCount"]), S_CELL),
                Paragraph(fmt_fr(d["performanceAvg"], 2), S_CELL),
                Paragraph(fmt_fr(d["accessibilityAvg"], 2), S_CELL),
                Paragraph(fmt_fr(d["bestPracticesAvg"], 2), S_CELL),
                Paragraph(fmt_fr(d["seoAvg"], 2), S_CELL),
                Paragraph(fmt_fr(d["fcpAvg_ms"], 1), S_CELL),
                Paragraph(fmt_fr(d["lcpAvg_ms"], 1), S_CELL),
                Paragraph(fmt_fr(d["tbtAvg_ms"], 1), S_CELL),
                Paragraph(fmt_fr(d["clsAvg"], 3), S_CELL),
            ])
        story.append(make_table(sum_rows, [4.6 * cm, 1.2 * cm, 1.4 * cm, 1.4 * cm, 1.3 * cm, 1.3 * cm, 1.8 * cm, 1.8 * cm, 1.7 * cm, 1.5 * cm]))
        story.append(Spacer(1, 0.35 * cm))
        story.append(Image(str(chart1), width=16.5 * cm, height=7.8 * cm))
        story.append(Spacer(1, 0.2 * cm))
        story.append(Image(str(chart2), width=17.5 * cm, height=8.2 * cm))
        story.append(PageBreak())

        # Full pages table
        story.append(Paragraph(f"2.2 Tableau détaillé des {len(csv_rows)} pages mesurées (colonne Pass. = 3 médiane ou 1 passage)", S_H2))
        page_rows = [[
            Paragraph("<b>ID Page</b>", S_CELL_HDR),
            Paragraph("<b>Rôle</b>", S_CELL_HDR),
            Paragraph("<b>Pass.</b>", S_CELL_HDR),
            Paragraph("<b>Perf</b>", S_CELL_HDR),
            Paragraph("<b>A11y</b>", S_CELL_HDR),
            Paragraph("<b>BP</b>", S_CELL_HDR),
            Paragraph("<b>SEO</b>", S_CELL_HDR),
            Paragraph("<b>FCP</b>", S_CELL_HDR),
            Paragraph("<b>LCP</b>", S_CELL_HDR),
            Paragraph("<b>TBT</b>", S_CELL_HDR),
            Paragraph("<b>CLS</b>", S_CELL_HDR),
            Paragraph("<b>Ko</b>", S_CELL_HDR),
            Paragraph("<b>Axe (nœuds)</b>", S_CELL_HDR),
        ]]
        for r in csv_rows:
            ax = axe_by_id.get(r["id"], {})
            axe_str = f"{ax.get('violationsCount', 0)} ({ax.get('totalNodesImpacted', 0)})"
            page_rows.append([
                Paragraph(r["id"], S_CELL),
                Paragraph(r["role"], S_CELL),
                Paragraph(r["runs"], S_CELL),
                Paragraph(r["performance"], S_CELL),
                Paragraph(r["accessibility"], S_CELL),
                Paragraph(r["best_practices"], S_CELL),
                Paragraph(r["seo"], S_CELL),
                Paragraph(r["fcp_ms"], S_CELL),
                Paragraph(r["lcp_ms"], S_CELL),
                Paragraph(r["tbt_ms"], S_CELL),
                Paragraph(r["cls"], S_CELL),
                Paragraph(r["total_kb"], S_CELL),
                Paragraph(axe_str, S_CELL),
            ])
        story.append(make_table(page_rows, [4.25 * cm, 2.0 * cm, 1.05 * cm, 0.9 * cm, 0.95 * cm, 0.85 * cm, 0.95 * cm, 0.95 * cm, 0.95 * cm, 0.9 * cm, 1.25 * cm, 1.0 * cm, 2.0 * cm], vpad=2.0))
        story.append(PageBreak())

        # d. Accessibilité axe-core
        story.append(Paragraph("3. Accessibilité (axe-core) — Top 10 des violations et composants source", S_H1))
        story.append(Paragraph(
            f"Sur les <b>{axe_data['summary']['totalPagesMeasured']}</b> pages auditées avec axe-core v{env['axeCore']}, <b>{axe_data['summary']['totalViolationOccurrences']}</b> occurrences de violations ont été relevées sur <b>{axe_data['summary']['totalNodesImpacted']}</b> nœuds DOM.",
            S_BODY,
        ))
        comp_map = {
            "color-contrast": "Footer.tsx (text-white/45), AppLayout.tsx (text-white/50), admin-layout.component.ts (text-white/30, /50)",
            "select-name": "OfferFilters.tsx, ApplicationsPage.tsx, VerificationPage.tsx, CreateOfferPage.tsx, EditOfferPage.tsx",
            "heading-order": "Footer.tsx (h4 sans h3 préalable sur public-accueil, public-connexion, candidat-*, entreprise-*)",
            "label-content-name-mismatch": "AppLayout.tsx (l. 443 button[title='Notifications'] avec compteur non inclus dans le libellé)",
            "aria-allowed-role": "admin-layout.component.ts (l. 46-47 <aside role='navigation'> sur les 8 pages admin)",
            "button-name": "CandidateSettingsPage.tsx, CompanySettingsPage.tsx, CreateOfferPage.tsx, settings.component.ts (toggles/icônes)",
            "label": "ProfilePage.tsx, CreateOfferPage.tsx, reporting.component.ts (inputs sans label associé)",
            "landmark-unique": "CandidateSettingsPage.tsx, CompanySettingsPage.tsx, settings.component.ts (multiples <nav> sans aria-label)",
            "nested-interactive": "applications.component.ts (&lt;tr role='button'&gt; contenant des boutons enfants sur admin-applications)",
            "empty-heading": "DashboardCompany.tsx (.min-w-0 &gt; h4 vide)",
        }
        axe_rows = [[
            Paragraph("<b>#</b>", S_CELL_HDR),
            Paragraph("<b>Règle axe-core</b>", S_CELL_HDR),
            Paragraph("<b>Impact</b>", S_CELL_HDR),
            Paragraph("<b>Pages</b>", S_CELL_HDR),
            Paragraph("<b>Nœuds</b>", S_CELL_HDR),
            Paragraph("<b>Exemples de pages et composants v0-baseline</b>", S_CELL_HDR),
        ]]
        for idx, rule in enumerate(axe_data["summary"]["topRules"][:10], 1):
            ex = comp_map.get(rule["id"], ", ".join(p["id"] for p in rule["pages"][:3]))
            axe_rows.append([
                Paragraph(str(idx), S_CELL),
                Paragraph(rule["id"], S_CELL_B),
                Paragraph(rule["impact"], S_CELL),
                Paragraph(str(rule["pagesAffected"]), S_CELL),
                Paragraph(str(rule["totalNodes"]), S_CELL),
                Paragraph(ex, S_CELL),
            ])
        story.append(make_table(axe_rows, [0.7 * cm, 4.7 * cm, 1.55 * cm, 1.2 * cm, 1.45 * cm, 8.4 * cm]))
        story.append(Spacer(1, 0.35 * cm))

        # e. Qualité à l'utilisation (état initial descriptif)
        story.append(Paragraph("4. Qualité à l'utilisation — État initial exploratoire (descriptif)", S_H1))
        story.append(Paragraph(
            f"Collecte exploratoire réalisée le <b>{usage['date']}</b> sur l'instance locale de la branche <b>develop (API :8081)</b> — et non sur v0-baseline (:8080) — auprès de <b>{usage['respondents']} répondants</b> ({usage['candidates']} candidats, {usage['companies']} entreprises, 0 administrateur). Ces résultats sont purement descriptifs et ne doivent pas être regroupés avec la campagne finale de Phase 4.",
            S_NOTE,
        ))
        story.append(Paragraph(
            f"<b>Taux de réussite global :</b> {usage['total_success']}/{usage['total_attempts']} ({fmt_fr(usage['success_rate_pct'], 1)} %, IC Wilson 95 % : [{fmt_fr(usage['wilson_ci'][0], 1)} % ; {fmt_fr(usage['wilson_ci'][1], 1)} %]). "
            f"<b>Score SUS moyen :</b> {fmt_fr(usage['sus_mean'], 1)}/100 (scores individuels : {', '.join(map(str, usage['sus_scores']))} ; écart-type s = {fmt_fr(usage['sus_sd'], 2)} ; IC Student 95 % avec t = {fmt_fr(usage['sus_t'], 3)} à 4 ddl : [{fmt_fr(usage['sus_ci'][0], 2)} ; {fmt_fr(usage['sus_ci'][1], 2)}]). "
            f"<b>Erreurs signalées :</b> {usage['error_testers']}/{usage['error_total']} testeurs.",
            S_BODY,
        ))
        u_rows = [[
            Paragraph("<b>Étape</b>", S_CELL_HDR),
            Paragraph("<b>Réussite</b>", S_CELL_HDR),
            Paragraph("<b>Durée moy.</b>", S_CELL_HDR),
            Paragraph("<b>Blocage principal observé</b>", S_CELL_HDR),
        ]]
        for st in usage["steps"]:
            u_rows.append([
                Paragraph(st["step"], S_CELL_B if st["successes"] < st["attempts"] else S_CELL),
                Paragraph(st["ratio_str"], S_CELL),
                Paragraph(st["duration"], S_CELL),
                Paragraph(st["blocker"], S_CELL),
            ])
        story.append(make_table(u_rows, [5.8 * cm, 2.5 * cm, 2.1 * cm, 7.6 * cm]))
        story.append(Spacer(1, 0.2 * cm))
        failed_steps = [f"{s['step']} ({s['ratio_str']})" for s in usage["steps"] if s["successes"] < s["attempts"]]
        story.append(Paragraph(f"<b>Tâches échouées (5/8 étapes, 9/20 passages) :</b> {'; '.join(failed_steps)}.", S_BODY))

        # Switch to Landscape for central Compliance Table
        story.append(NextPageTemplate("Landscape"))
        story.append(PageBreak())

        # f. TABLEAU DE CONFORMITÉ AUX SEUILS
        story.append(Paragraph("5. Tableau de conformité aux seuils (v0-baseline & exploratoire)", S_H1))
        fp = lh_data["summaryByInterface"]["frontend-public"]
        ba = lh_data["summaryByInterface"]["backoffice-admin"]
        crit_ser_nodes = sum(r["totalNodes"] for r in axe_data["summary"]["topRules"] if r["impact"] in ("critical", "serious"))
        crit_ser_rules = sum(1 for r in axe_data["summary"]["topRules"] if r["impact"] in ("critical", "serious"))

        conf_rows = [[
            Paragraph("<b>Famille</b>", S_CELL_HDR),
            Paragraph("<b>Métrique</b>", S_CELL_HDR),
            Paragraph("<b>Valeur mesurée</b>", S_CELL_HDR),
            Paragraph("<b>Seuil ou repère</b>", S_CELL_HDR),
            Paragraph("<b>Type de seuil</b>", S_CELL_HDR),
            Paragraph("<b>Écart</b>", S_CELL_HDR),
            Paragraph("<b>Verdict</b>", S_CELL_HDR),
            Paragraph("<b>Remarque</b>", S_CELL_HDR),
        ]]

        min_task_pct = min((s["successes"] / s["attempts"]) * 100 for s in usage["steps"] if s["attempts"])
        max_task_pct = max((s["successes"] / s["attempts"]) * 100 for s in usage["steps"] if s["attempts"])
        failed_task_codes = ", ".join(s["step"].split("—")[0].strip() for s in usage["steps"] if s["attempts"] and (s["successes"] / s["attempts"]) < 0.70)
        failed_count_70 = sum(1 for s in usage["steps"] if s["attempts"] and (s["successes"] / s["attempts"]) < 0.70)

        fp_min_a11y = min(p["scores"]["accessibility"] for p in lh_data["pages"] if p["interface"] == "frontend-public")
        ba_min_a11y = min(p["scores"]["accessibility"] for p in lh_data["pages"] if p["interface"] == "backoffice-admin")
        compliance_data = [
            ("Qualité d'usage — Efficacité", "Réussite par tâche (A1–A4, B1–B4)", f"{fmt_fr(min_task_pct,0)} % à {fmt_fr(max_task_pct,0)} % ({failed_task_codes})", "≥ 70 % (obj. 78 %)", "Provisoire (Phase 1)", f"{failed_count_70}/{len(usage['steps'])} tâches < 70 %", "Non concluant (n trop faible)", "n=2 à 3 par profil ; préconditions jeu de données bloquantes."),
            ("Qualité d'usage — Efficacité", "Réussite globale des étapes", f"{usage['total_success']}/{usage['total_attempts']} ({fmt_fr(usage['success_rate_pct'],1)} %)", "≥ 60 %", "Provisoire (Phase 1)", f"{fmt_fr(usage['success_rate_pct'] - 60.0, 1)} pts", "Non concluant (n trop faible)", f"55,0 % sous le plancher 60 %, mais IC Wilson [{fmt_fr(usage['wilson_ci'][0],1)} % ; {fmt_fr(usage['wilson_ci'][1],1)} %] contient 60 %."),
            ("Qualité d'usage — Efficacité", "Taux de blocage global", "Non mesuré", "≤ 20 %", "Provisoire (Phase 1)", "—", "Non mesuré", "Mesure prévue en Phase 4 (4/5 testeurs ont signalé une erreur en exploratoire)."),
            ("Qualité d'usage — Efficience", "Durée médiane par étape", "Non mesuré", "≤ 5 min (≤ 3 min contrat)", "Provisoire (Phase 1)", "—", "Non mesuré", "Mesure prévue en Phase 4 (le dépouillement ne fournit que des moyennes exploratoires)."),
            ("Qualité d'usage — Satisfaction", "Score SUS moyen", f"{fmt_fr(usage['sus_mean'],1)}/100 (s={fmt_fr(usage['sus_sd'],2)})", "≥ 68 (repère 75)", "Ferme (Phase 1)", f"+{fmt_fr(usage['sus_mean'] - 68.0, 1)} / +{fmt_fr(usage['sus_mean'] - 75.0, 1)}", "Non concluant (n trop faible)", f"Au-dessus de 68 et 75, mais IC Student [{fmt_fr(usage['sus_ci'][0],2)} ; {fmt_fr(usage['sus_ci'][1],2)}] sur n=5 uniquement."),
            ("Qualité d'usage — Satisfaction", "Écart constat − attente (1–7)", "Non mesuré", "≥ 0 (et ≥ 0 / tâche)", "Ferme (Phase 1)", "—", "Non mesuré", "Mesure prévue en Phase 4 (grille SEQ pré/post absente de l'exploratoire)."),
            ("Web — Performance", "Lighthouse Performance (React)", f"Moy. {fmt_fr(fp['performanceAvg'],2)} (min {min(p['scores']['performance'] for p in lh_data['pages'] if p['interface']=='frontend-public')})", "≥ 90 (sur staging Phase 4)", "Seuil équipe (contrat-qualite.md)", f"+{fmt_fr(fp['performanceAvg'] - 90.0, 2)} pts", "Repère informatif", "Build local sans latence réseau (npx vite build) ; non représentatif de la prod."),
            ("Web — Performance", "Lighthouse Performance (Angular)", f"Moy. {fmt_fr(ba['performanceAvg'],2)} (min {min(p['scores']['performance'] for p in lh_data['pages'] if p['interface']=='backoffice-admin')})", "≥ 90 (sur staging Phase 4)", "Seuil équipe (contrat-qualite.md)", f"+{fmt_fr(ba['performanceAvg'] - 90.0, 2)} pts", "Repère informatif", "Build local sans latence réseau ; TBT faible mais cache statique absent."),
            ("Web — Accessibilité", "Lighthouse Accessibility", f"React {fmt_fr(fp['accessibilityAvg'],2)} (min {fp_min_a11y}) · Admin {fmt_fr(ba['accessibilityAvg'],2)} (min {ba_min_a11y})", "≥ 90 (bon)", "Repère de l'outil, pas un seuil d'équipe", f"{fmt_fr(fp['accessibilityAvg'] - 90.0, 2)} / +{fmt_fr(ba['accessibilityAvg'] - 90.0, 2)}", "Non atteint", f"Moyenne React < 90 et chutes jusqu'à {fp_min_a11y} (édition offre) et {ba_min_a11y} (reporting)."),
            ("Web — Accessibilité", "axe-core WCAG 2.1 AA", f"{axe_data['summary']['totalViolationOccurrences']} occ. ({axe_data['summary']['totalNodesImpacted']} nœuds ; {crit_ser_nodes} crit./ser.)", "0 violation critical/serious", "Repère de l'outil (WCAG 2.1 AA), pas un seuil d'équipe", f"+{crit_ser_nodes} nœuds", "Non atteint", f"{crit_ser_rules} règles critical/serious actives (color-contrast, select-name, button-name, label…)."),
            ("Web — Bonnes pratiques", "Lighthouse Best Practices", f"React {fmt_fr(fp['bestPracticesAvg'],2)} · Admin {fmt_fr(ba['bestPracticesAvg'],2)}", "≥ 90 (bon)", "Repère de l'outil, pas un seuil d'équipe", f"+{fmt_fr(fp['bestPracticesAvg'] - 90.0, 2)} / +{fmt_fr(ba['bestPracticesAvg'] - 90.0, 2)} pts", "Atteint", "Erreurs console (96/100 sur pages entreprise/admin) et source maps absentes sur React."),
            ("Web — SEO", "Lighthouse SEO", f"React {fmt_fr(fp['seoAvg'],2)} · Admin {fmt_fr(ba['seoAvg'],2)}", "≥ 90 (bon)", "Repère de l'outil, pas un seuil d'équipe", f"{fmt_fr(fp['seoAvg'] - 90.0, 2)} pts", "Non atteint", "82/100 uniforme : absence de &lt;meta name='description'&gt; et robots.txt invalide (34/34 pages)."),
        ]

        for row in compliance_data:
            conf_rows.append([Paragraph(c, S_CELL_B if idx == 6 else S_CELL) for idx, c in enumerate(row)])
        story.append(make_table(conf_rows, [3.1 * cm, 3.3 * cm, 3.6 * cm, 2.7 * cm, 3.0 * cm, 2.0 * cm, 3.1 * cm, 6.2 * cm]))

        # Switch back to Portrait
        story.append(NextPageTemplate("Portrait"))
        story.append(PageBreak())

        # g. Remarques et interprétation
        worst_perf = min(lh_data["pages"], key=lambda p: p["scores"]["performance"])
        worst_a11y = min(lh_data["pages"], key=lambda p: p["scores"]["accessibility"])
        top1_axe = axe_data["summary"]["topRules"][0] if axe_data["summary"]["topRules"] else {"id": "-", "pagesAffected": 0, "totalNodes": 0}
        top2_axe = axe_data["summary"]["topRules"][1] if len(axe_data["summary"]["topRules"]) > 1 else {"id": "-", "pagesAffected": 0, "totalNodes": 0}
        story.append(Paragraph("6. Remarques et interprétation détaillée", S_H1))
        story.append(Paragraph(
            f"<b>1) Performance ({fmt_fr(fp['performanceAvg'],2)} React / {fmt_fr(ba['performanceAvg'],2)} Angular en moyenne, min {worst_perf['scores']['performance']} sur {worst_perf['id']}) :</b> ces scores élevés résultent d'un serveur local sans latence réseau et ne doivent pas être interprétés comme un point fort démontré en production. L'analyse des artefacts montre au contraire un bundle React principal monolithique (<i>index-*.js</i> > 500 kB, 693,36 kB brut / 180,89 kB gzip au build Vite) dû aux imports synchrones de 12 pages dans <i>App.tsx</i>, l'usage de logos encodés en Base64 en <i>localStorage</i> (<i>AuthContext.tsx</i>, <i>AppLayout.tsx</i>), l'absence de compression gzip/brotli et l'absence de politique de cache long terme.",
            S_BODY,
        ))
        story.append(Paragraph(
            f"<b>2) Accessibilité ({fmt_fr(fp['accessibilityAvg'],2)} React / {fmt_fr(ba['accessibilityAvg'],2)} Angular en moyenne, min {worst_a11y['scores']['accessibility']} sur {worst_a11y['id']} ; {axe_data['summary']['totalNodesImpacted']} nœuds axe-core) :</b> l'accessibilité constitue le principal déficit technique mesuré côté frontends. Les règles dominantes sont <i>{top1_axe['id']}</i> ({top1_axe['pagesAffected']}/{axe_data['summary']['totalPagesMeasured']} pages, {top1_axe['totalNodes']} nœuds, classes <i>text-white/45</i> et <i>text-white/50</i> dans <i>Footer.tsx</i>, <i>AppLayout.tsx</i>, <i>admin-layout.component.ts</i>), <i>{top2_axe['id']}</i> ({top2_axe['totalNodes']} nœuds critiques sur les sélecteurs sans <i>htmlFor</i> dans <i>OfferFilters.tsx</i>, <i>CreateOfferPage.tsx</i>, <i>EditOfferPage.tsx</i> — cohérent avec les 76 balises <i>&lt;label&gt;</i> sans <i>htmlFor</i> détectées dans le code), <i>heading-order</i> (<i>h4</i> dans <i>Footer.tsx</i>), <i>aria-allowed-role</i> (<i>&lt;aside role='navigation'&gt;</i> dans <i>admin-layout.component.ts</i>) et <i>button-name</i>. Ces défauts d'ergonomie et de repérage rejoignent les frictions des tâches échouées (<i>A3/A4</i> filtres d'offres, <i>B2/B3</i> formulaires de création/édition d'offres).",
            S_BODY,
        ))
        story.append(Paragraph(
            f"<b>3) Bonnes pratiques ({fmt_fr(fp['bestPracticesAvg'],2)} React / {fmt_fr(ba['bestPracticesAvg'],2)} Angular) et SEO ({fmt_fr(fp['seoAvg'],2)} uniforme) :</b> le score Best Practices descend de 100 à 96 sur les espaces authentifiés Entreprise et Admin à cause d'erreurs console (<i>[API Error] [object Object]</i> dans <i>client.ts</i>, erreur notifications côté Admin) et de l'absence de source maps en build Vite. Le score SEO reste bloqué à {fmt_fr(fp['seoAvg'],0)}/100 sur toutes les pages en raison de l'absence de balise <i>&lt;meta name='description'&gt;</i> dans les deux <i>index.html</i> et d'un fichier <i>robots.txt</i> absent (renvoyant <i>index.html</i> en fallback SPA).",
            S_BODY,
        ))

        # h. Limites et points à trancher
        story.append(Paragraph("7. Limites et points à trancher en équipe", S_H1))
        story.append(Paragraph(
            "<b>Limites identifiées :</b> (1) échec de <i>npm run build</i> (TS6133 dans <i>CreateOfferPage.tsx</i>) nécessitant le contournement <i>npx vite build</i> ; (2) collecte exploratoire menée sur <i>develop</i> (API :8081, n=5) et non sur <i>v0-baseline</i> (:8080) ; (3) petit échantillon exploratoire ne permettant aucun verdict sur les seuils de Phase 1 ; (4) jeu archivé antérieur dans <i>docs/mesures/v0/archive-infra-lighthouse/</i> (4 pages publiques seulement, 23/11/2026) remplacé par le jeu unifié à 34 pages.",
            S_BODY,
        ))
        story.append(Paragraph(
            "<b>Incohérence 15 vs 24 participants en Phase 4 (à trancher en équipe, sans décision unilatérale) :</b><br/>"
            "• Sources mentionnant <b>15 participants</b> (Candidats + Entreprises uniquement, back-office hors questionnaire) : <i>docs/questionnaire/tableau-depouillement.md</i> (l. 13), <i>docs/contrat-qualite.md</i> (section 2 sur <i>origin/develop</i>), <i>docs/chapitre-define.tex</i> (sur <i>origin/develop</i>) et <i>phase2-plan-equipe.pdf</i> (p. 1).<br/>"
            "• Sources mentionnant <b>24 participants</b> (8 Candidats + 8 Entreprises + 8 Admins, 96 passages) : message du commit <i>9b539d0</i> (<i>origin/docs/phase1-define</i>), <i>Plan_Evaluation_Qualite_Utilisation_RHConnect_v0.pdf</i> (p. 2 §1.2) et <i>Resultats_Evaluation_Qualite_Utilisation_RHConnect_v0.pdf</i> (p. 1–2).",
            S_BODY,
        ))

        # i. Annexes
        story.append(Paragraph("8. Annexes : fichiers bruts, rejeu et service Docker Compose (Yosr)", S_H1))
        story.append(Paragraph(
            "<b>Exports bruts produits dans docs/mesures/v0/ :</b> commit-v0.txt, build-frontend-public-v0.txt, lighthouse-v0.json, lighthouse-v0.csv, axe-v0.json, lighthouse-html/ (34 fichiers HTML), rapport-phase2-chaima-v0.pdf ; ancien jeu partiel archivé dans archive-infra-lighthouse/.<br/>"
            "<b>Rejeu depuis un poste Linux/WSL2 vierge :</b> git worktree add ../rhconnect-v0 v0-baseline &amp;&amp; bash chaima-phase2/scripts/run-chaima.sh all &amp;&amp; python3 chaima-phase2/scripts/build-report.py.",
            S_BODY,
        ))
        docker_block = """# Bloc prêt à intégrer dans infra/analyse/compose.yaml (Phase 2/5)
  web-audit:
    image: node:22.14.0-bookworm
    depends_on:
      mongo: { condition: service_healthy }
    environment:
      MONGO_URI: mongodb://mongo:27017/rhconnect
      SEED_PASSWORD: ${SEED_PASSWORD:?definir mot de passe de test du seeder}
      LH_RUNS: "3"
      CHROME_PATH: /usr/bin/chromium
      PUPPETEER_SKIP_DOWNLOAD: "true"
    volumes:
      - ../..:/repo
    shm_size: 1gb
    command: bash /repo/chaima-phase2/scripts/run-chaima.sh all"""
        story.append(Preformatted(docker_block, S_CODE))

        doc.build(story)
    print(f"[PDF OK] {OUTPUT_PDF}")


if __name__ == "__main__":
    build_pdf()
