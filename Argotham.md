# Argotham 
## Current Structure & Technical Summary

**Document Type:** Algorithm Technical Documentation
**Version:** Initial Design Summary
**Status:** Experimental / Testing Phase

---

## 1. Overview

Argotham သည် ByteArray အတွင်းရှိ Data များကို ကိန်းဂဏန်းတစ်ခုအဖြစ် ပြောင်းလဲပြီး၊ ထိုကိန်းဂဏန်းကို သတ်မှတ်ထားသော Bit Width များအလိုက် ထပ်ခါတလဲလဲ Division ပြုလုပ်ခြင်းဖြင့် Data ကို ကိုယ်စားပြုရန် ရည်ရွယ်ထားသော Compression Algorithm ဖြစ်သည်။

အဓိကရည်ရွယ်ချက်မှာ မူရင်း Data ကို ပြန်လည်ရယူနိုင်စွမ်း (Lossless Reconstruction) မပျက်စေဘဲ မူရင်း Data ထက် Bit အရေအတွက် ပိုနည်းစေရန် ဖြစ်သည်။

## 2. Core Concepts

Argotham ၏ လက်ရှိဒီဇိုင်းတွင် အဓိကအယူအဆ ၄ ခု ပါဝင်သည်။

1. **Byte Normalization** — Signed Byte များကို 0–255 အတွင်းရှိ ကိန်းဂဏန်းများအဖြစ် ပြောင်းလဲခြင်း။
2. **Leading Zero Reduction** — ရှေ့ဆုံးတွင်ရှိသော 0 များကို ဖယ်ရှားပြီး အရေအတွက်ကို မှတ်သားခြင်း။
3. **Quotient & Remainder Division** — Data ကို Quotient (Q) နှင့် Remainder (R) အဖြစ် ထပ်ခါတလဲလဲ ခွဲခြမ်းခြင်း။
4. **Shared Value Detection** — Quotient နှင့် Remainder တူညီလာပါက တူညီသောတန်ဖိုးကို တစ်ကြိမ်သာ သိမ်းဆည်းခြင်း။

## 3. Encoding Process

### Step 0 — Byte Normalization

မူရင်း ByteArray ရှိ Signed Byte များကို Positive Value အဖြစ် ပြောင်းလဲသည်။

Formula:

`positiveValue = signedByte + 128`

ဥပမာ -

| Original Byte | Positive Value |
|---:|---:|
| -128 | 0 |
| -127 | 1 |
| 0 | 128 |
| 127 | 255 |

ထို့နောက် ရှေ့ဆုံးရှိ 0 များကို ရေတွက်ပြီး ဖယ်ရှားသည်။

- `leadingZeroCount` ကို မှတ်သားသည်။
- ကျန်ရှိသော Byte များကို BigInteger တစ်ခုအဖြစ် ပေါင်းစည်းသည်။
- Byte တစ်ခုစီသည် 8 Bits ဖြစ်သည်။

### Step 1 — Dynamic H Schedule

Division ပြုလုပ်မည့် H တန်ဖိုးများကို မူရင်း Input ByteArray အရွယ်အစားအပေါ် မူတည်၍ သတ်မှတ်သည်။

Formula:

`Initial H = (Input Byte Count × 8) / 2`

ထို့နောက် H ကို 2 အထိ ထက်ဝက်စီ လျှော့ချသည်။

ဥပမာ -

| Input Size | H Schedule |
|---:|---|
| 8 Bytes | 32, 16, 8, 4, 2 |
| 16 Bytes | 64, 32, 16, 8, 4, 2 |
| 32 Bytes | 128, 64, 32, 16, 8, 4, 2 |

မှတ်ချက် - H Schedule ကို Leading Zero ဖယ်ရှားပြီးနောက် ကျန်ရှိသော Byte အရေအတွက်ဖြင့် မတွက်ပါ။ မူရင်း Input Size ကိုသာ အသုံးပြုသည်။

### Step 2 — Quotient & Remainder Division

Loop တစ်ကြိမ်စီတွင် သတ်မှတ်ထားသော H အပေါ်မူတည်၍ M ကို တွက်ချက်သည်။

Formula:

`M = 2^H - 1`

ထို့နောက် လက်ရှိ Number (N) ကို M ဖြင့် စားသည်။

`N = Q × M + R`

ထွက်လာသော Q နှင့် R များကို စစ်ဆေးသည်။

- R ကို လက်ရှိ Loop ၏ Remainder အဖြစ် သိမ်းဆည်းသည်။
- Q နှင့် R မတူပါက နောက် Loop အတွက် `N = Q` သတ်မှတ်သည်။
- Q နှင့် R တူညီပါက Shared Value အဖြစ် သတ်မှတ်ပြီး Loop ကို ရပ်တန့်သည်။

### Step 3 — Shared Value Detection

အဓိကစစ်ဆေးချက်မှာ -

`Q == R`

ဖြစ်သည်။

ထိုအခြေအနေတွင် Q နှင့် R သည် တူညီသောကြောင့် တန်ဖိုးတစ်ခုတည်းကိုသာ သိမ်းဆည်းသည်။

ဥပမာ -

- Loop 1 တွင် R1 သိမ်းဆည်းသည်။
- Loop 2 တွင် Shared ဖြစ်ပါက R2 အဖြစ် Shared Value တစ်ခုသာ သိမ်းဆည်းသည်။
- Loop 5 တွင် Shared ဖြစ်ပါက R1, R2, R3, R4 နှင့် Shared Value ကိုသာ သိမ်းဆည်းသည်။

Shared Value ဖြစ်သောအခါ ထပ်နေသော Q နှင့် R ကို နှစ်ကြိမ်မသိမ်းပါ။

## 4. Encoded Data Structure

လက်ရှိ Implementation တွင် Encoded Data ကို အောက်ပါအချက်အလက်များဖြင့် ကိုယ်စားပြုထားသည်။

- `originalByteCount` — မူရင်း ByteArray အရွယ်အစား။
- `leadingZeroCount` — ဖယ်ရှားထားသော ရှေ့ဆုံး Zero အရေအတွက်။
- `remainders` — Loop တစ်ခုစီမှ ရရှိသော Remainder များ။
- `isShared` — Shared Value ဖြစ်/မဖြစ်။
- `terminalQ` — Normal အဆုံးသတ်ဖြစ်ပါက နောက်ဆုံးကျန်ရှိသော Quotient။

Remainder တစ်ခုစီကို ၎င်း၏ H အရွယ်အစားအတိုင်း Bit ဖြင့် ကိုယ်စားပြုနိုင်သည်။

ဥပမာ -

| Field | Bit Width |
|---|---:|
| R1 (H=32) | 32 Bits |
| R2 (H=16) | 16 Bits |
| R3 (H=8) | 8 Bits |
| R4 (H=4) | 4 Bits |
| R5 (H=2) | 2 Bits |

Remainder သည် သတ်မှတ်ထားသော H Bits အတွင်း အမြဲကိုယ်စားပြုနိုင်သည်။

## 5. Decoding Process

Decoding သည် Encoding လုပ်ငန်းစဉ်၏ ပြောင်းပြန်ဖြစ်သည်။

### Step 1 — Initial Value Reconstruction

Normal အဆုံးသတ်ဖြစ်ပါက `terminalQ` ကို စတင်အသုံးပြုသည်။

Shared အဆုံးသတ်ဖြစ်ပါက Shared Value ကို စတင်အသုံးပြုသည်။

Shared ဖြစ်သောအခါ -

`N = Shared Value × 2^H`

အကြောင်းမှာ Q နှင့် R တူညီသောအခါ -

`N = Q × (2^H - 1) + Q`

ဖြစ်ပြီး ရလဒ်မှာ `Q × 2^H` ဖြစ်သောကြောင့် ဖြစ်သည်။

### Step 2 — Reverse Division

သိမ်းဆည်းထားသော Remainder များကို နောက်ဆုံးမှ အစသို့ ပြန်လည်အသုံးပြုသည်။

Formula:

`N = Q × M + R`

ဤနည်းဖြင့် မူရင်း BigInteger ကို ပြန်လည်တည်ဆောက်သည်။

### Step 3 — Byte Restoration

1. BigInteger ကို 8-Bit Byte များအဖြစ် ပြန်လည်ခွဲထုတ်သည်။
2. ဖယ်ရှားထားသော Leading Zero များကို ပြန်ထည့်သည်။
3. Positive Value များကို Signed Byte အဖြစ် ပြန်ပြောင်းသည်။

Formula:

`originalByte = positiveValue - 128`

နောက်ဆုံးတွင် မူရင်း ByteArray ကို ပြန်လည်ရရှိရမည်။

## 6. Current Compression Measurement

လက်ရှိစမ်းသပ်မှုတွင် Payload Bit အရေအတွက်ကို အောက်ပါအတိုင်း တွက်ချက်သည်။

**Shared Ending:**

`Total Bits = Sum of all Remainder H widths`

**Normal Ending:**

`Total Bits = Sum of all Remainder H widths + Terminal Q bitLength`

ဤတွက်ချက်မှုသည် လက်ရှိ Payload အရွယ်အစားကိုသာ တိုင်းတာခြင်းဖြစ်သည်။

အမှန်တကယ် File Format တစ်ခုအဖြစ် သိမ်းဆည်းနိုင်ရန် လိုအပ်သော Metadata၊ Header၊ Loop Information နှင့် အခြား Control Bits များကို ထည့်သွင်းတွက်ချက်ရဦးမည်။

## 7. Current Design Limitations

လက်ရှိ Algorithm သည် စမ်းသပ်ဆဲအဆင့်ဖြစ်ပြီး အောက်ပါအချက်များကို ဆက်လက်စစ်ဆေးရန် လိုအပ်သည်။

1. Payload Bit အရေအတွက်သည် မူရင်း Data ထက် အမြဲနည်းမည်ဟု အာမမခံနိုင်သေးပါ။
2. Terminal Q နှင့် Shared Ending ကို Binary Format ထဲတွင် ခွဲခြားသတ်မှတ်နိုင်မည့် နည်းလမ်း လိုအပ်သည်။
3. Original Byte Count နှင့် Leading Zero Count ကဲ့သို့သော Metadata များ၏ ကုန်ကျစရိတ်ကို ထည့်တွက်ရမည်။
4. Encoded Data ကို အမှန်တကယ် ByteArray အဖြစ် သိမ်းဆည်းနိုင်မည့် Serialization Format မသတ်မှတ်ရသေးပါ။
5. Input Size အမျိုးမျိုး၊ Edge Cases နှင့် Random Data များဖြင့် Compression Ratio နှင့် Lossless Reconstruction ကို စမ်းသပ်ရမည်။

## 8. Current Development Objective

လက်ရှိ Development ၏ အဓိကဦးတည်ချက်မှာ -

**မူရင်း Data ကို အပြည့်အဝ ပြန်လည်ရယူနိုင်ပြီး၊ Metadata အပါအဝင် အမှန်တကယ် သိမ်းဆည်းရမည့် Bit အရေအတွက်သည် မူရင်း Data ထက် နည်းသွားနိုင်သည့် Algorithm တစ်ခု တည်ဆောက်ရန် ဖြစ်သည်။**

ထို့ကြောင့် လက်ရှိအဆင့်တွင် Algorithm ၏ Mathematical Reversibility၊ Payload Size နှင့် Binary Serialization တို့ကို သီးခြားစီ စမ်းသပ်သွားမည်။

---

**Document Status:** Current Structure Recorded
**Next Focus:** Encoding/Decoding Verification → Binary Format Design → Actual Compression Ratio Testing
