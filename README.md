# 🧮 Modern Android Scientific Calculator & Tools Suite

A modern Android Scientific Calculator, Unit Converter and Financial Suite built with **Kotlin**, **Jetpack Compose**, **Material 3** and **Room Database**.

## 📥 Download

Get the latest APK from [Releases](https://github.com/chiragsharma006/CalculatorApp/releases/latest) (Android 8.0+). Android may ask you to allow installation from unknown sources.

---

## ✨ Key Features

### 🧮 Scientific & Standard Calculator
- **Morphing keypad:** Smooth transition between Standard and Scientific modes, with a DEG/RAD switch.
- **Trigonometry:** `sin`, `cos`, `tan`, `csc`, `sec`, `cot`, with `2nd` (inverse) and `hyp` (hyperbolic) options.
- **Advanced math:** `xʸ`, `x³`, `√`, `³√`, `ˣ√y`, `logₓy`, `ln`, `log`, `eˣ`, `2ˣ`, `10ˣ`, `|x|`, `n!`, `1/x`.
- **Smart input:** Implicit multiplication (`2π`, `5ln(e)`), automatic bracket balancing and an `Ans` key.
- **Smart percentages:** Additions, discounts, multiplication and standalone percentages.

### 🪟 Floating Calculator
- Use the calculator over any app, in Standard or Scientific mode.
- Built-in History, drag-to-resize and minimise-to-bubble.

### 🎯 Cursor Editing
- Tap or drag to place the cursor anywhere in an expression, with haptic feedback.
- Insert or delete characters and functions at the cursor.

### 🌐 Number Formatting
- **Indian** (`12,34,567`) or **International** (`1,234,567`), switchable from the 3-dot menu.

### 🧰 20 Converters & Tools
- **11 unit converters:** Currency (72 currencies), Length, Area, Volume, Weight/Mass, Temperature, Speed, Pressure, Power, Data Storage and Data Speed.
- **Unit picker:** Live search, Metric/Imperial grouping and an A–Z scrollbar where helpful.
- **Programmer:** Real-time DEC, HEX, OCT and BIN conversion.
- **Finance:** Loan & EMI, Investment & SIP, GST (3%, 5%, 18%, 40% and custom rates) and Discount.
- **Date, time & health:** Date, Time, Age and BMI calculators.

### 🎨 Design & History
- AMOLED black, light and system themes.
- Two-pane landscape layout.
- Persistent calculation history with one-tap recall.

### 🔔 In-App Updates
- Checks GitHub Releases, shows what's new, and lets you download, skip or wait.

---

## 🔐 Permissions

| Permission | Why it's needed |
|---|---|
| Display over other apps | Floating calculator |
| Location | Suggesting your local currency |
| Internet | Exchange rates and update checks |

On Android 13+, you may need to allow restricted settings before enabling the floating calculator. The app shows you how.

---

## 🛠️ Tech Stack & Architecture

- **Language:** Kotlin 2.1
- **UI:** Jetpack Compose (Material 3)
- **Storage:** Room Database & DataStore Preferences
- **Architecture:** MVVM with unidirectional data flow
- **SDK:** Minimum API 26 (Android 8.0), target API 35 (Android 15)

---

## 🚀 Building & Running

1. Clone the repository:
   ```bash
   git clone https://github.com/chiragsharma006/CalculatorApp.git
   ```
2. Open the project in **Android Studio** (Ladybug or newer).
3. Let Gradle sync, then click **Run ▶️**.
4. Or build a debug APK from the command line:
   ```bash
   ./gradlew assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`

---

## 📄 License

This project is open source and available under the [MIT License](LICENSE).
