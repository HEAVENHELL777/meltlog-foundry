[README.md](https://github.com/user-attachments/files/36600008/README.md)
# MeltLog

**Foundry Melting Logsheet & Charge Register**

MeltLog is a smart foundry management application designed to digitize daily induction furnace operations, charge calculations, power consumption tracking, and chemical analysis. Built for 5-furnace operations (**Furnaces A–E**), it replaces manual paper registers with fast, accurate, AI-assisted digital workflows and print-ready reporting.

---

## Key Features

### 1. 5-Furnace Fleet Management
- Track daily heats, shift operations, and production totals across **Furnaces A, B, C, D, and E**.
- Monitor rated and maximum fill capacities with automatic overfill warnings.
- Track furnace lining life and heat counts per campaign.

### 2. AI Handwritten Register Scanner
- Powered by **Gemini Vision** to scan handwritten *Heat-wise Charge Calculation Register* photos.
- Automatically extracts heat entries, charge weights, and material breakdowns directly into daily digital logsheets.

### 3. Spectrometer Auto-Feed
- Extracts **11-element chemical analysis** (`C`, `Si`, `Mn`, `Cr`, `Ni`, `Nb`, `S`, `P`, `Mo`, `V`, `W`) from lab photos or multi-page PDF spectrometer certificates.
- Automatically matches results to the corresponding heat numbers with built-in grade specification validation.

### 4. Customizable Material Columns
- Flexibly add, rename, or reorder up to **50 Base Charge** materials and **30 Late Addition** materials to match your foundry's exact alloy and scrap inventory.

### 5. Production & Energy Analytics
- Interactive **Daily, Monthly, and Yearly** trend graphs.
- Monitor key foundry KPIs including:
  - Total Charge Weight
  - Power Consumption (kWh)
  - Specific Energy Consumption (**kWh/Ton**)
  - Melt Rate
  - Furnace Time Loss & Delays

### 6. Form F-MFG-001 PDF Editor & Export
- Built-in editor to customize, preview, save, and share print-ready **A4 Landscape Form F-MFG-001** PDF logsheets.
- Export structured production and charge data to **CSV** for spreadsheet analysis and archiving.

---

## Typical Daily Workflow

1. **Select Date & Furnace:** Open the active shift logsheet for Furnaces A–E.
2. **Log Heats:** Enter charge weights manually or scan a handwritten charge register using the **AI Scanner**.
3. **Attach Chemistry:** Upload a spectrometer photo or PDF certificate to auto-populate 11-element chemical analysis.
4. **Review Analytics:** Check kWh/Ton, melt rate, and time-loss trends across daily, monthly, or yearly views.
5. **Export Reports:** Generate and share the print-ready **Form F-MFG-001** PDF or download a CSV summary.

---

## Privacy & Production Data

If you are hosting this repository on GitHub, consider keeping the repository **Private** whenever it includes live production logsheets, furnace capacities, or internal Form F-MFG-001 records.

---

## Author

**Developed by:** Pratik P. Patil
