/* ==========================================================================
   Rent Hisab — Smart Rent Ledger (Official Product Landing Page Script)
   Interactive Service Switcher, Case Study Filter, FAQ Accordion, Lightbox
   ========================================================================== */

(function () {
  const SERVICE_MODULES = {
    onboarding: {
      badge: "Guided First-Time Setup",
      title: "Add New Property Right After Login — Residential, Commercial or Both",
      lead:
        "Brand-new users land straight on the clean Add New Property screen before entering the Dashboard. Pick your property category, enter building details with automatic state DISCOM detection, add your UPI ID, and jump directly into your live dashboard.",
      screenshot: "screenshots/screen_property_setup.png",
      caption: "Real Rent Hisab Add New Property Screen • Residential, Commercial or Both + Auto DISCOM",
      bullets: [
        "Choose Only Residential (Flats), Only Commercial (Shops & Offices), or Both right on setup.",
        "Enter locality & city to auto-detect your Indian state electricity board (TGSPDCL, BESCOM, MSEDCL & more).",
        "Configure Monthly Budget, Rent Target, and Owner UPI ID for 1-tap tenant payment links.",
        "Saves straight to your encrypted cloud vault and redirects immediately to your personalized Dashboard."
      ]
    },
    dashboard: {
      badge: "Live Collection & Silent UPI Sync",
      title: "Real-Time Net Balance & Automatic UPI Rent Matching",
      lead:
        "See every rupee collected, every expense disbursed, and every pending unit in one glance. Background UPI Auto-Sync silently matches tenant rent transfers without cluttering your notification bar.",
      screenshot: "screenshots/screen_dashboard.png",
      caption: "Real Rent Hisab Dashboard • Top-Bar ₹ Plans Button, Add Tenant Quick Action & Tap-to-Expand Sections",
      bullets: [
        "Instant Net Balance In-Hand with operating margin % and rent target progress bar.",
        "Top-bar ₹ Subscription Plans button sits neatly beside the Notifications bell icon.",
        "One-tap Quick Actions for Add Expense, Add Tenant (Flat / Shop), and Record Rent.",
        "Urgent Collections, Recent Cash Flow & Maintenance start closed—tap any card to expand."
      ]
    },
    tenants: {
      badge: "Residential, Commercial & Mixed Properties",
      title: "Dedicated Residential & Commercial Directory with KYC Vault",
      lead:
        "Configure each property as Only Residential, Only Commercial, or Both. Manage flats and shops cleanly with verified Aadhaar KYC, ₹50 stamp-paper ready Rental Agreement PDFs, and electricity unit alerts.",
      screenshot: "screenshots/screen_tenants.png",
      caption: "Real Rent Hisab Tenants Screen • Residential & Commercial Tabs, KYC & Unit Alerts",
      bullets: [
        "Smart property mode shows only Residential, only Commercial, or both tabs automatically.",
        "Built-in ₹50 bond-paper formatted Rental Agreement PDF generator ready to print.",
        "Aadhaar card & tenant document vault plus full Past Tenant move-out history.",
        "High electricity consumption alerts (>250U threshold) right on tenant cards."
      ]
    },
    bills: {
      badge: "All-India DISCOM Tariffs & WhatsApp/SMS",
      title: "Automated Monthly Billing, Common Current Split & 1-Tap Dispatch",
      lead:
        "Generate itemized rent + water + electricity bills on the 1st of every month. Preview clean tenant bill messages and share via WhatsApp or SMS with zero manual calculation errors.",
      screenshot: "screenshots/screen_bills.png",
      caption: "Real Rent Hisab Monthly Bills Screen • TGSPDCL Tariffs, Common Bill Split & Preview",
      bullets: [
        "All-India DISCOM catalog (TGSPDCL, BESCOM, MSEDCL, TNEB, BSES & more) + manual tariffs.",
        "Automatic Common Current Bill splitting strictly across residential flats.",
        "Live Bill Message Preview per unit with instant WhatsApp & SMS sharing.",
        "Automated 3-day rent due reminders and post-5th overdue follow-ups."
      ]
    },
    overview: {
      badge: "Multi-Month P&L & Owner Reports",
      title: "Financial Overview Analytics & CA-Ready Owner PDF Statements",
      lead:
        "Switch seamlessly between 1M, 3M, 6M, and All-Time horizons to compare rental inflows against property expenses. Export clean, audit-ready Owner Financial PDFs for tax filing in one tap.",
      screenshot: "screenshots/screen_overview.png",
      caption: "Real Rent Hisab Financial Overview • 3M Net Operating Income & Income vs Expenses Chart",
      bullets: [
        "Multi-month Net Operating Income and real-time profit margin calculations.",
        "Visual Monthly Income vs Property Expenses bar comparison across billing cycles.",
        "One-tap Owner Financial PDF preview, save, and WhatsApp/email sharing.",
        "Per-property and consolidated cash flow audit trail with UTR payment proofs."
      ]
    },
    expenses: {
      badge: "Gemini AI Receipt Scanner & CA Export",
      title: "Smart Expense Ledger with AI Auto-Scan & Budget Guardrails",
      lead:
        "Track utilities, watchman salaries, and building maintenance against your monthly budget. Snap a photo of any vendor bill to auto-extract amounts and categories using Gemini AI.",
      screenshot: "screenshots/screen_expenses.png",
      caption: "Real Rent Hisab Expense Ledger • Budget Utilization, Gemini Auto-Scan & CA Export",
      bullets: [
        "Live Monthly Budget utilization progress bar across Utilities, Staff, Maintenance & Misc.",
        "Gemini AI Receipt Auto-Scan extracts vendor, date, and amount from bill photos.",
        "One-tap Monthly CA Report export in PDF and Excel-ready CSV formats.",
        "Verified receipt slip attachments permanently backed up in your cloud vault."
      ]
    },
    repairs: {
      badge: "Ticket Lifecycle & Vendor Accountability",
      title: "Maintenance & Repairs Ticketing Linked Directly to Expenses",
      lead:
        "Never lose track of a leaky tap, lift AMC, or 3-phase MCB issue. Log maintenance tickets per flat or shop, assign local plumbers/electricians, track estimated costs, and resolve with full history.",
      screenshot: "screenshots/screen_repairs.png",
      caption: "Real Rent Hisab Repairs Screen • Active Tickets, Trades Filter & Vendor Assignment",
      bullets: [
        "Filter tickets by Open, In Progress, Resolved, or trade (Plumbing, Electrical, Appliance).",
        "Assign local vendors with estimated repair budgets and logged dates.",
        "One-tap Mark Resolved converts completed repairs cleanly into your expense ledger.",
        "Instant visibility on open repairs right from the main Dashboard."
      ]
    },
    vault: {
      badge: "Sovereign Cloud Security & Auto-Debit",
      title: "Day-1 Cloud Account Vault with Google Sign-In & Phone OTP",
      lead:
        "Every ledger record, tenant document, and payment history syncs securely to your private Firebase Cloud Vault. Enjoy 30 days of unrestricted free access, followed by effortless UPI AutoPay / Auto-Debit.",
      screenshot: "screenshots/screen_auth.png",
      caption: "Real Rent Hisab Sign-In Screen • Sovereign Vault, Google & Phone OTP Login",
      bullets: [
        "One-tap Google Sign-In or 6-digit SMS Phone OTP login across Android devices.",
        "256-bit encrypted cloud sync ensures zero data loss when switching phones.",
        "30-day full free trial for every new property owner — zero feature limits.",
        "Flexible Monthly, Quarterly, Half-Yearly & Yearly Auto-Debit plans via Razorpay UPI AutoPay."
      ]
    }
  };

  // Sticky navbar elevation
  const navbar = document.getElementById("navbar");
  window.addEventListener(
    "scroll",
    function () {
      if (!navbar) return;
      navbar.classList.toggle("scrolled", window.scrollY > 16);
    },
    { passive: true }
  );

  // Mobile menu drawer
  const menuBtn = document.getElementById("mobileMenuBtn");
  const mobileDrawer = document.getElementById("mobileDrawer");
  if (menuBtn && mobileDrawer) {
    menuBtn.addEventListener("click", function () {
      const isOpen = mobileDrawer.classList.toggle("open");
      menuBtn.setAttribute("aria-expanded", String(isOpen));
    });
    mobileDrawer.querySelectorAll("a").forEach(function (link) {
      link.addEventListener("click", function () {
        mobileDrawer.classList.remove("open");
        menuBtn.setAttribute("aria-expanded", "false");
      });
    });
  }

  // Interactive Service Tabs
  const serviceTabs = document.querySelectorAll(".service-tab");
  const badgeEl = document.getElementById("spotlightBadge");
  const titleEl = document.getElementById("spotlightTitle");
  const leadEl = document.getElementById("spotlightLead");
  const bulletsEl = document.getElementById("spotlightBullets");
  const imgEl = document.getElementById("spotlightImg");
  const captionEl = document.getElementById("spotlightCaption");
  const phoneTriggerEl = document.getElementById("spotlightPhoneTrigger");

  function renderService(key) {
    const mod = SERVICE_MODULES[key];
    if (!mod) return;

    serviceTabs.forEach(function (btn) {
      const active = btn.getAttribute("data-service") === key;
      btn.classList.toggle("active", active);
      btn.setAttribute("aria-selected", String(active));
    });

    if (badgeEl) badgeEl.textContent = mod.badge;
    if (titleEl) titleEl.textContent = mod.title;
    if (leadEl) leadEl.textContent = mod.lead;
    if (imgEl) {
      imgEl.src = mod.screenshot;
      imgEl.alt = mod.caption;
    }
    if (captionEl) captionEl.textContent = mod.caption;
    if (phoneTriggerEl) {
      phoneTriggerEl.setAttribute("data-lightbox-src", mod.screenshot);
      phoneTriggerEl.setAttribute("data-lightbox-caption", mod.caption);
    }
    if (bulletsEl) {
      bulletsEl.innerHTML = mod.bullets
        .map(function (text) {
          return (
            '<li><span class="b-dot" aria-hidden="true">✓</span><span>' +
            text +
            "</span></li>"
          );
        })
        .join("");
    }
  }

  serviceTabs.forEach(function (btn) {
    btn.addEventListener("click", function () {
      renderService(btn.getAttribute("data-service"));
    });
  });

  // Service Bento Card "Inspect Screen" shortcuts
  document.querySelectorAll("[data-jump-service]").forEach(function (btn) {
    btn.addEventListener("click", function () {
      const targetKey = btn.getAttribute("data-jump-service");
      renderService(targetKey);
      const spotlight = document.getElementById("servicesSpotlight");
      if (spotlight) {
        spotlight.scrollIntoView({ behavior: "smooth", block: "center" });
      }
    });
  });

  // Case Study Filter Pills
  const caseFilterBtns = document.querySelectorAll(".case-filter-btn");
  const caseCards = document.querySelectorAll(".case-card");
  caseFilterBtns.forEach(function (btn) {
    btn.addEventListener("click", function () {
      const filter = btn.getAttribute("data-case-filter");
      caseFilterBtns.forEach(function (b) {
        b.classList.toggle("active", b === btn);
      });
      caseCards.forEach(function (card) {
        const category = card.getAttribute("data-case-category");
        const visible = filter === "all" || category === filter;
        card.classList.toggle("hidden", !visible);
      });
    });
  });

  // FAQ Accordion
  document.querySelectorAll(".faq-trigger").forEach(function (trigger) {
    trigger.addEventListener("click", function () {
      const item = trigger.closest(".faq-item");
      if (!item) return;
      const wasOpen = item.classList.contains("open");
      document.querySelectorAll(".faq-item").forEach(function (el) {
        el.classList.remove("open");
        const t = el.querySelector(".faq-trigger");
        if (t) t.setAttribute("aria-expanded", "false");
      });
      if (!wasOpen) {
        item.classList.add("open");
        trigger.setAttribute("aria-expanded", "true");
      }
    });
  });

  // Screenshot Lightbox Modal
  const lightbox = document.getElementById("lightbox");
  const lightboxImg = document.getElementById("lightboxImg");
  const lightboxCaption = document.getElementById("lightboxCaption");
  const lightboxClose = document.getElementById("lightboxClose");

  function openLightbox(src, caption) {
    if (!lightbox || !lightboxImg) return;
    lightboxImg.src = src;
    lightboxImg.alt = caption || "Rent Hisab App Screenshot";
    if (lightboxCaption) lightboxCaption.textContent = caption || "";
    lightbox.classList.add("open");
    lightbox.setAttribute("aria-hidden", "false");
    document.body.style.overflow = "hidden";
  }

  function closeLightbox() {
    if (!lightbox) return;
    lightbox.classList.remove("open");
    lightbox.setAttribute("aria-hidden", "true");
    document.body.style.overflow = "";
  }

  document.querySelectorAll("[data-lightbox-src]").forEach(function (el) {
    el.addEventListener("click", function () {
      openLightbox(
        el.getAttribute("data-lightbox-src"),
        el.getAttribute("data-lightbox-caption")
      );
    });
  });

  if (lightboxClose) {
    lightboxClose.addEventListener("click", closeLightbox);
  }
  if (lightbox) {
    lightbox.addEventListener("click", function (e) {
      if (e.target === lightbox) closeLightbox();
    });
  }
  document.addEventListener("keydown", function (e) {
    if (e.key === "Escape") closeLightbox();
  });

  // Initialize default service tab
  renderService("dashboard");

  // ==========================================================================
  // Narrated 8-Screen Video Walkthrough Engine (Web Speech + Android TTS Bridge)
  // ==========================================================================
  const VIDEO_EPISODES = [
    {
      id: "onboarding",
      shortTitle: "Add Property",
      title: "First-Time Add New Property Setup",
      duration: "0:24",
      screenshot: "screenshots/screen_property_setup.png",
      beats: [
        {
          label: "Residential, Commercial or Both",
          hotspotX: 50,
          hotspotY: 43,
          scale: 1.09,
          translateY: "2%",
          text: "When a new landlord logs in for the first time, Rent Hisab opens the Add New Property form first. Simply pick Only Residential for flats, Only Commercial for shops and offices, or Both for mixed buildings."
        },
        {
          label: "Building Details & Auto DISCOM",
          hotspotX: 50,
          hotspotY: 68,
          scale: 1.12,
          translateY: "-9%",
          text: "Enter your property name, building label, locality and city. Rent Hisab automatically detects your state electricity board like TGSPDCL, BESCOM, or MSEDCL, and lets you set your monthly budget, rent target, and UPI ID."
        },
        {
          label: "Save & Open Dashboard",
          hotspotX: 50,
          hotspotY: 88,
          scale: 1.1,
          translateY: "-15%",
          text: "Tap Save Property and Go to Dashboard. Your building is saved to your encrypted cloud vault and Rent Hisab immediately redirects you to your personalized Owner Dashboard."
        }
      ]
    },
    {
      id: "dashboard",
      shortTitle: "Owner Dashboard",
      title: "Live Owner Dashboard & Silent UPI Sync",
      duration: "0:24",
      screenshot: "screenshots/screen_dashboard.png",
      beats: [
        {
          label: "Net Balance & Top-Bar ₹ Plans",
          hotspotX: 68,
          hotspotY: 8,
          scale: 1.07,
          translateY: "3%",
          text: "Welcome to Rent Hisab — Smart Rent Ledger. Use the top bar to switch properties, tap the Rupee icon beside the notifications bell anytime to view Subscription Plans, and see Net Balance In-Hand, margin, collected rent, and expenses at a glance."
        },
        {
          label: "Silent UPI Auto-Sync",
          hotspotX: 50,
          hotspotY: 54,
          scale: 1.12,
          translateY: "-5%",
          text: "Track your live rent target progress across all residential flats and commercial shops. Whenever a tenant pays via UPI, silent background auto-sync marks them Paid automatically without cluttering your notifications."
        },
        {
          label: "Add Tenant & Tap-to-Open Cards",
          hotspotX: 50,
          hotspotY: 75,
          scale: 1.11,
          translateY: "-14%",
          text: "Use one-tap Quick Actions to add expenses, tap the dark-green Add Tenant card to onboard a flat or shop, or record rent. Urgent Collections, Recent Cash Flow, and Maintenance start neatly closed—just tap any section to open it."
        }
      ]
    },
    {
      id: "tenants",
      shortTitle: "Tenants & KYC",
      title: "Residential & Commercial Tenants + KYC Vault",
      duration: "0:24",
      screenshot: "screenshots/screen_tenants.png",
      beats: [
        {
          label: "Residential & Commercial Tabs",
          hotspotX: 50,
          hotspotY: 26,
          scale: 1.08,
          translateY: "4%",
          text: "In the Tenants tab, Rent Hisab adapts automatically to your property mode—displaying only Residential flats, only Commercial shops, or both side by side."
        },
        {
          label: "KYC & >250U Meter Alerts",
          hotspotX: 54,
          hotspotY: 50,
          scale: 1.12,
          translateY: "-4%",
          text: "Monitor total rent, collected funds, and pending dues at a glance. Every tenant card shows KYC verification badges and alerts you automatically if electricity consumption crosses your two-hundred-fifty unit threshold."
        },
        {
          label: "₹50 Stamp Agreement PDFs",
          hotspotX: 50,
          hotspotY: 69,
          scale: 1.08,
          translateY: "-10%",
          text: "Tap Add New Flat or Tenant to onboard residents, store Aadhaar photos in your cloud vault, and generate ready-to-print fifty-rupee bond-paper rental agreement PDFs in one tap."
        }
      ]
    },
    {
      id: "bills",
      shortTitle: "Bills & DISCOM",
      title: "Monthly Bills, DISCOM Tariffs & WhatsApp/SMS",
      duration: "0:24",
      screenshot: "screenshots/screen_bills.png",
      beats: [
        {
          label: "Auto-Generate Schedule",
          hotspotX: 50,
          hotspotY: 28,
          scale: 1.08,
          translateY: "4%",
          text: "The Monthly Bills screen automates your entire billing cycle. Create new monthly bills in one tap or schedule automatic bill generation on the first of every month."
        },
        {
          label: "DISCOM & Common Split",
          hotspotX: 50,
          hotspotY: 48,
          scale: 1.13,
          translateY: "-3%",
          text: "Configure All-India electricity board tariffs like TGSPDCL, BESCOM, or MSEDCL, and automatically split common lift and corridor electricity bills strictly across residential flats."
        },
        {
          label: "Live Bill Message Preview",
          hotspotX: 50,
          hotspotY: 78,
          scale: 1.11,
          translateY: "-15%",
          text: "Before sharing, review the itemized Bill Message Preview for any flat or shop, then dispatch via WhatsApp or SMS with automated overdue reminders after the fifth."
        }
      ]
    },
    {
      id: "overview",
      shortTitle: "Financial Overview",
      title: "Multi-Month Financial Overview & CA PDFs",
      duration: "0:22",
      screenshot: "screenshots/screen_overview.png",
      beats: [
        {
          label: "3M Net Operating Income",
          hotspotX: 50,
          hotspotY: 27,
          scale: 1.08,
          translateY: "4%",
          text: "Switch to Financial Overview to measure your true Net Operating Income across one month, three months, six months, or all-time property history."
        },
        {
          label: "Income vs Expenses Chart",
          hotspotX: 50,
          hotspotY: 60,
          scale: 1.12,
          translateY: "-8%",
          text: "Compare monthly rental inflows against property expenses side by side in crisp interactive bar charts so you can spot seasonal costs and protect your operating margin."
        },
        {
          label: "CA-Ready PDF Export",
          hotspotX: 50,
          hotspotY: 84,
          scale: 1.1,
          translateY: "-14%",
          text: "Select any month to inspect reconciled cash flow totals, and export an audit-ready Owner Financial PDF statement for effortless tax and CA filing."
        }
      ]
    },
    {
      id: "expenses",
      shortTitle: "Expenses & AI",
      title: "Expense Ledger & Gemini AI Receipt Scanner",
      duration: "0:22",
      screenshot: "screenshots/screen_expenses.png",
      beats: [
        {
          label: "Monthly Budget Guardrails",
          hotspotX: 50,
          hotspotY: 36,
          scale: 1.08,
          translateY: "3%",
          text: "The Expense Ledger tracks every property disbursement against your monthly budget, neatly categorized into Utilities, Maintenance, Staff Salaries, and Miscellaneous."
        },
        {
          label: "Gemini AI Auto-Scan",
          hotspotX: 64,
          hotspotY: 61,
          scale: 1.13,
          translateY: "-7%",
          text: "Skip manual typing with Gemini AI Auto-Scan. Simply pick or capture a photo of any vendor bill, and Rent Hisab extracts the vendor name, date, and amount automatically."
        },
        {
          label: "PDF & Excel CA Reports",
          hotspotX: 58,
          hotspotY: 73,
          scale: 1.1,
          translateY: "-12%",
          text: "Export verified expense slips in PDF or Excel format for your Chartered Accountant in one tap, with every receipt safely archived in your cloud vault."
        }
      ]
    },
    {
      id: "repairs",
      shortTitle: "Repairs & Vendors",
      title: "Maintenance & Repairs Ticketing",
      duration: "0:20",
      screenshot: "screenshots/screen_repairs.png",
      beats: [
        {
          label: "Active Repairs Overview",
          hotspotX: 50,
          hotspotY: 26,
          scale: 1.08,
          translateY: "4%",
          text: "Switch to the Repairs tab to track every open, in-progress, and resolved maintenance issue across your flats and shops, complete with estimated repair budgets."
        },
        {
          label: "Trade & Vendor Tracking",
          hotspotX: 50,
          hotspotY: 56,
          scale: 1.11,
          translateY: "-5%",
          text: "Filter tickets by Plumbing, Electrical, or Appliance trades, assign trusted local technicians, and keep full accountability on logged dates and vendor costs."
        },
        {
          label: "One-Tap Resolution",
          hotspotX: 50,
          hotspotY: 76,
          scale: 1.1,
          translateY: "-13%",
          text: "Once repairs are complete, tap Mark Resolved to close the ticket and maintain a permanent maintenance history linked to every unit."
        }
      ]
    },
    {
      id: "vault",
      shortTitle: "Vault & AutoPay",
      title: "Sovereign Cloud Vault, Login & Auto-Debit",
      duration: "0:22",
      screenshot: "screenshots/screen_auth.png",
      beats: [
        {
          label: "256-Bit Cloud Vault",
          hotspotX: 50,
          hotspotY: 36,
          scale: 1.08,
          translateY: "3%",
          text: "Your entire portfolio is protected inside Rent Hisab’s Sovereign Cloud Vault with two-hundred-fifty-six-bit encryption and real-time cloud backup from Day One."
        },
        {
          label: "Google & Phone OTP",
          hotspotX: 50,
          hotspotY: 79,
          scale: 1.12,
          translateY: "-12%",
          text: "Sign in securely using Google or six-digit Phone OTP. If you ever switch phones, all properties, tenants, agreements, bills, and receipts restore automatically."
        },
        {
          label: "30-Day Trial • From ₹100",
          hotspotX: 50,
          hotspotY: 56,
          scale: 1.06,
          translateY: "-4%",
          text: "Every new landlord gets thirty full days completely free, followed by seamless Auto-Debit plans starting at just one hundred rupees per month via Razorpay UPI AutoPay."
        }
      ]
    }
  ];

  const vScreenImg = document.getElementById("videoScreenImg");
  const vHotspot = document.getElementById("videoHotspot");
  const vHotspotLabel = document.getElementById("videoHotspotLabel");
  const vEpPill = document.getElementById("videoEpPill");
  const vEpTitle = document.getElementById("videoEpTitle");
  const vBeatPills = document.getElementById("videoBeatPills");
  const vCaptionText = document.getElementById("videoCaptionText");
  const vProgressFill = document.getElementById("videoProgressFill");
  const vProgressTrack = document.getElementById("videoProgressTrack");
  const vPlayPauseBtn = document.getElementById("videoPlayPauseBtn");
  const vPrevBtn = document.getElementById("videoPrevBtn");
  const vNextBtn = document.getElementById("videoNextBtn");
  const vMuteBtn = document.getElementById("videoMuteBtn");
  const vSpeedBtn = document.getElementById("videoSpeedBtn");
  const vAutoAdvance = document.getElementById("videoAutoAdvance");
  const vVoiceBars = document.getElementById("voiceBars");
  const vVoiceStatusText = document.getElementById("videoVoiceStatusText");
  const vPlaylist = document.getElementById("videoPlaylist");
  const heroWatchTourBtn = document.getElementById("heroWatchTourBtn");

  if (vScreenImg && vPlaylist) {
    let epIndex = 0;
    let beatIndex = 0;
    let isPlaying = false;
    let isMuted = false;
    const speeds = [0.9, 1.0, 1.15, 1.3];
    let speedIdx = 1;
    let fallbackTimer = null;
    let speechToken = 0;

    function clearSpeechTimers() {
      if (fallbackTimer) {
        clearTimeout(fallbackTimer);
        fallbackTimer = null;
      }
    }

    function stopVoiceAudio() {
      speechToken += 1;
      clearSpeechTimers();
      try {
        if (window.AndroidVoiceBridge && typeof window.AndroidVoiceBridge.stop === "function") {
          window.AndroidVoiceBridge.stop();
        }
      } catch (_) {}
      try {
        if ("speechSynthesis" in window) {
          window.speechSynthesis.cancel();
        }
      } catch (_) {}
      if (vVoiceBars) vVoiceBars.classList.remove("speaking");
    }

    function pickBestVoice() {
      if (!("speechSynthesis" in window)) return null;
      const voices = window.speechSynthesis.getVoices() || [];
      return (
        voices.find(function (v) { return /en[-_]IN/i.test(v.lang); }) ||
        voices.find(function (v) { return /^en/i.test(v.lang) && /natural|google|samantha|aria/i.test(v.name); }) ||
        voices.find(function (v) { return /^en/i.test(v.lang); }) ||
        null
      );
    }

    function renderPlaylist() {
      vPlaylist.innerHTML = VIDEO_EPISODES.map(function (ep, idx) {
        const activeClass = idx === epIndex ? " active" : "";
        return (
          '<button type="button" class="playlist-card' + activeClass + '" data-ep-idx="' + idx + '">' +
            '<div class="playlist-thumb-wrap">' +
              '<img src="' + ep.screenshot + '" alt="' + ep.title + '" loading="lazy" />' +
              '<span class="playlist-play-badge">▶ ' + ep.duration + '</span>' +
            '</div>' +
            '<span class="playlist-ep-num">Screen 0' + (idx + 1) + '</span>' +
            '<span class="playlist-ep-name">' + ep.shortTitle + '</span>' +
          '</button>'
        );
      }).join("");

      vPlaylist.querySelectorAll(".playlist-card").forEach(function (card) {
        card.addEventListener("click", function () {
          const nextIdx = parseInt(card.getAttribute("data-ep-idx"), 10);
          selectEpisode(nextIdx, true);
        });
      });
    }

    function renderCurrentFrame() {
      const ep = VIDEO_EPISODES[epIndex];
      const beat = ep.beats[beatIndex];
      const totalBeats = VIDEO_EPISODES.reduce(function (acc, item) { return acc + item.beats.length; }, 0);
      let completedBeats = 0;
      for (let i = 0; i < epIndex; i++) completedBeats += VIDEO_EPISODES[i].beats.length;
      completedBeats += beatIndex + 1;
      const pct = Math.round((completedBeats / totalBeats) * 100);

      vScreenImg.src = ep.screenshot;
      vScreenImg.alt = ep.title;
      vScreenImg.style.transform =
        "scale(" + beat.scale + ") translateY(" + beat.translateY + ")";

      if (vHotspot) {
        vHotspot.style.left = beat.hotspotX + "%";
        vHotspot.style.top = beat.hotspotY + "%";
      }
      if (vHotspotLabel) vHotspotLabel.textContent = beat.label;
      if (vEpPill) vEpPill.textContent = "Episode " + (epIndex + 1) + " of " + VIDEO_EPISODES.length + " • " + ep.duration;
      if (vEpTitle) vEpTitle.textContent = ep.title;
      if (vCaptionText) vCaptionText.textContent = beat.text;
      if (vProgressFill) vProgressFill.style.width = pct + "%";
      if (vProgressTrack) vProgressTrack.setAttribute("aria-valuenow", String(pct));

      if (vBeatPills) {
        vBeatPills.innerHTML = ep.beats
          .map(function (b, idx) {
            return (
              '<button type="button" class="beat-pill' + (idx === beatIndex ? " active" : "") + '" data-beat-idx="' + idx + '">' +
              (idx + 1) + ". " + b.label +
              "</button>"
            );
          })
          .join("");
        vBeatPills.querySelectorAll(".beat-pill").forEach(function (btn) {
          btn.addEventListener("click", function () {
            beatIndex = parseInt(btn.getAttribute("data-beat-idx"), 10);
            if (isPlaying) {
              playCurrentBeat();
            } else {
              renderCurrentFrame();
            }
          });
        });
      }

      vPlaylist.querySelectorAll(".playlist-card").forEach(function (card, idx) {
        card.classList.toggle("active", idx === epIndex);
      });

      if (vPlayPauseBtn) {
        vPlayPauseBtn.textContent = isPlaying ? "⏸ Pause Tour" : "▶ Play with Voice-Over";
      }
      if (vVoiceStatusText) {
        if (!isPlaying) {
          vVoiceStatusText.textContent = "Voice-Over Ready";
        } else if (isMuted) {
          vVoiceStatusText.textContent = "Playing (Muted Captions)";
        } else {
          vVoiceStatusText.textContent = "Narrating Aloud…";
        }
      }
    }

    function advanceBeatOrEpisode() {
      if (!isPlaying) return;
      const ep = VIDEO_EPISODES[epIndex];
      if (beatIndex + 1 < ep.beats.length) {
        beatIndex += 1;
        playCurrentBeat();
        return;
      }
      if (vAutoAdvance && vAutoAdvance.checked && epIndex + 1 < VIDEO_EPISODES.length) {
        epIndex += 1;
        beatIndex = 0;
        playCurrentBeat();
        return;
      }
      isPlaying = false;
      stopVoiceAudio();
      renderCurrentFrame();
      if (vVoiceStatusText) vVoiceStatusText.textContent = "Walkthrough Complete • Replay Anytime";
    }

    // Callback invoked by AndroidVoiceBridge when native TextToSpeech finishes a line
    window.__onRentLedgerVoiceDone = function (doneToken) {
      if (doneToken !== speechToken || !isPlaying) return;
      clearSpeechTimers();
      if (vVoiceBars) vVoiceBars.classList.remove("speaking");
      fallbackTimer = setTimeout(advanceBeatOrEpisode, 450);
    };

    function playCurrentBeat() {
      stopVoiceAudio();
      isPlaying = true;
      renderCurrentFrame();

      const ep = VIDEO_EPISODES[epIndex];
      const beat = ep.beats[beatIndex];
      const myToken = speechToken;
      const rate = speeds[speedIdx];
      const estimatedMs = Math.max(4200, Math.round((beat.text.split(/\s+/).length / 2.5) * 1000 / rate));

      if (isMuted) {
        if (vVoiceBars) vVoiceBars.classList.remove("speaking");
        fallbackTimer = setTimeout(function () {
          if (myToken === speechToken) advanceBeatOrEpisode();
        }, estimatedMs);
        return;
      }

      if (vVoiceBars) vVoiceBars.classList.add("speaking");

      // 1. Prefer native Android TTS bridge when inside RentLedger Android app WebView
      if (window.AndroidVoiceBridge && typeof window.AndroidVoiceBridge.speak === "function") {
        try {
          window.AndroidVoiceBridge.speak(beat.text, rate, myToken);
          fallbackTimer = setTimeout(function () {
            if (myToken === speechToken) advanceBeatOrEpisode();
          }, estimatedMs + 6000);
          return;
        } catch (_) {}
      }

      // 2. Use standard Browser Web Speech API
      if ("speechSynthesis" in window && typeof SpeechSynthesisUtterance !== "undefined") {
        try {
          const utter = new SpeechSynthesisUtterance(beat.text);
          const voice = pickBestVoice();
          if (voice) utter.voice = voice;
          utter.lang = (voice && voice.lang) || "en-IN";
          utter.rate = rate;
          utter.pitch = 1.0;
          utter.onend = function () {
            if (myToken !== speechToken || !isPlaying) return;
            clearSpeechTimers();
            if (vVoiceBars) vVoiceBars.classList.remove("speaking");
            fallbackTimer = setTimeout(advanceBeatOrEpisode, 450);
          };
          utter.onerror = function () {
            if (myToken !== speechToken || !isPlaying) return;
            clearSpeechTimers();
            fallbackTimer = setTimeout(advanceBeatOrEpisode, estimatedMs);
          };
          window.speechSynthesis.speak(utter);
          fallbackTimer = setTimeout(function () {
            if (myToken === speechToken) advanceBeatOrEpisode();
          }, estimatedMs + 7000);
          return;
        } catch (_) {}
      }

      // 3. Timed visual captions fallback if browser has no TTS voices
      fallbackTimer = setTimeout(function () {
        if (myToken === speechToken) advanceBeatOrEpisode();
      }, estimatedMs);
    }

    function selectEpisode(idx, autoPlay) {
      epIndex = (idx + VIDEO_EPISODES.length) % VIDEO_EPISODES.length;
      beatIndex = 0;
      if (autoPlay) {
        playCurrentBeat();
      } else {
        stopVoiceAudio();
        isPlaying = false;
        renderCurrentFrame();
      }
    }

    if (vPlayPauseBtn) {
      vPlayPauseBtn.addEventListener("click", function () {
        if (isPlaying) {
          isPlaying = false;
          stopVoiceAudio();
          renderCurrentFrame();
        } else {
          playCurrentBeat();
        }
      });
    }
    if (vPrevBtn) {
      vPrevBtn.addEventListener("click", function () {
        selectEpisode(epIndex - 1, isPlaying);
      });
    }
    if (vNextBtn) {
      vNextBtn.addEventListener("click", function () {
        selectEpisode(epIndex + 1, isPlaying);
      });
    }
    if (vMuteBtn) {
      vMuteBtn.addEventListener("click", function () {
        isMuted = !isMuted;
        vMuteBtn.textContent = isMuted ? "🔇 Muted" : "🔊 Voice On";
        if (isPlaying) {
          playCurrentBeat();
        } else {
          renderCurrentFrame();
        }
      });
    }
    if (vSpeedBtn) {
      vSpeedBtn.addEventListener("click", function () {
        speedIdx = (speedIdx + 1) % speeds.length;
        vSpeedBtn.textContent = speeds[speedIdx].toFixed(1) + "×";
        if (isPlaying) playCurrentBeat();
      });
    }
    if (heroWatchTourBtn) {
      heroWatchTourBtn.addEventListener("click", function () {
        setTimeout(function () {
          if (!isPlaying) selectEpisode(0, true);
        }, 450);
      });
    }

    window.addEventListener("beforeunload", stopVoiceAudio);
    if ("speechSynthesis" in window) {
      window.speechSynthesis.getVoices();
    }

    renderPlaylist();
    renderCurrentFrame();
  }
})();
