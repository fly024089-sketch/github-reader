package com.hhhj.githubreader;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * GitHub 优选 —— GitHub 项目阅读器
 * 数据来自 GitHub 官方公开 API（无需登录）：拉取全站 Star 最高、近期崛起、Fork 最多的项目，
 * 在本地按内容自动分类、按综合人气排序，并给出中文速览与推荐理由。
 */
public class MainActivity extends Activity {

    static final int BG = 0xFF0D1117, CARD = 0xFF161B22, CARD2 = 0xFF1F2733;
    static final int TEXT = 0xFFE6EDF3, SUB = 0xFF8B949E, ACCENT = 0xFF2F81F7;
    static final int GOLD = 0xFFFFC857, GREEN = 0xFF3FB950, PINK = 0xFFF778BA;

    // ---------------- 数据模型 ----------------
    static class Repo {
        String fullName = "", desc = "", language = "", htmlUrl = "", homepage = "";
        String license = "", avatar = "", createdAt = "", pushedAt = "";
        long stars, forks, watchers, issues;
        List<String> topics = new ArrayList<>();
        Set<String> flags = new HashSet<>(); // top / rising / forked
        String category = "🧰 实用工具";
        String category2 = "";
        double score;

        JSONObject toJson() {
            try {
                JSONObject o = new JSONObject();
                o.put("full_name", fullName); o.put("description", desc);
                o.put("language", language); o.put("html_url", htmlUrl);
                o.put("homepage", homepage); o.put("license", license);
                o.put("owner_avatar", avatar); o.put("created_at", createdAt);
                o.put("pushed_at", pushedAt); o.put("stargazers_count", stars);
                o.put("forks_count", forks); o.put("watchers_count", watchers);
                o.put("open_issues_count", issues);
                o.put("topics", new JSONArray(topics));
                o.put("flags", new JSONArray(new ArrayList<>(flags)));
                return o;
            } catch (Exception e) { return new JSONObject(); }
        }

        static Repo fromJson(JSONObject o) {
            Repo r = new Repo();
            r.fullName = o.optString("full_name");
            r.desc = o.isNull("description") ? "" : o.optString("description");
            r.language = o.isNull("language") ? "" : o.optString("language");
            r.htmlUrl = o.optString("html_url");
            if (r.htmlUrl.isEmpty()) r.htmlUrl = "https://github.com/" + r.fullName;
            r.homepage = o.isNull("homepage") ? "" : o.optString("homepage");
            Object lic = o.opt("license");
            if (lic instanceof JSONObject) r.license = ((JSONObject) lic).optString("spdx_id");
            else if (lic != null && lic != JSONObject.NULL) r.license = String.valueOf(lic);
            JSONObject owner = o.optJSONObject("owner");
            r.avatar = owner != null ? owner.optString("avatar_url") : o.optString("owner_avatar");
            r.createdAt = o.optString("created_at");
            r.pushedAt = o.optString("pushed_at");
            r.stars = o.optLong("stargazers_count");
            r.forks = o.optLong("forks_count");
            r.watchers = o.optLong("watchers_count");
            r.issues = o.optLong("open_issues_count");
            JSONArray tp = o.optJSONArray("topics");
            if (tp != null) for (int i = 0; i < tp.length(); i++) r.topics.add(tp.optString(i));
            JSONArray fl = o.optJSONArray("flags");
            if (fl != null) for (int i = 0; i < fl.length(); i++) r.flags.add(fl.optString(i));
            return r;
        }

        String owner() { int i = fullName.indexOf('/'); return i > 0 ? fullName.substring(0, i) : fullName; }
        String name() { int i = fullName.indexOf('/'); return i > 0 ? fullName.substring(i + 1) : fullName; }
    }

    // ---------------- 自动分类规则（按 topics/名称/简介关键词打分） ----------------
    static final LinkedHashMap<String, String[]> CAT_RULES = new LinkedHashMap<>();
    static final Map<String, String> CAT_DESC = new HashMap<>();
    static {
        CAT_RULES.put("🤖 AI 大模型", new String[]{"llm","large-language-model","language-model","gpt","transformer","machine-learning","deep-learning","neural-network","neural","diffusion","stable-diffusion","pytorch","tensorflow","ollama","embedding","embeddings","fine-tuning","inference","huggingface","model","models","llama","qwen","deepseek","gemma","mistral","whisper","speech-recognition","computer-vision","object-detection","yolo","ocr","nlp","natural-language-processing","training","dataset","ml","ai-model","generative-ai","text-generation","image-generation"});
        CAT_RULES.put("🧠 AI 应用与智能体", new String[]{"ai-agent","ai-agents","agent","agents","agentic","chatbot","ai-assistant","ai-tools","ai-tool","chatgpt","openai","claude","gemini","langchain","rag","prompt","prompts","mcp","ai-app","ai-application","autonomous-agents","multi-agent","voice-assistant","ai-chat","copilot","code-assistant","ai-coding","text-to-speech","speech-to-text","ai-writing","ai-image","ai-video","ai-search","ai-automation","workflow-automation","n8n","automation"});
        CAT_RULES.put("📚 学习资源", new String[]{"awesome","awesome-list","tutorial","tutorials","learn","learning","book","books","roadmap","interview","interview-preparation","course","courses","education","guide","cheatsheet","handbook","examples","curriculum","study","resources","resource","list","lists","collection","practice","exercises","algorithm","algorithms","leetcode","coding-challenge","build-your-own","from-scratch","free-programming-books","computer-science","system-design","programming-books","learn-to-code","coding-interview","data-structures","curated","curated-list"});
        CAT_RULES.put("🌍 网络代理与下载", new String[]{"proxy","vpn","shadowsocks","v2ray","clash","tunnel","circumvention","socks5","wireguard","openvpn","trojan","xray","sing-box","dns","cdn","reverse-proxy","ngrok","frp","p2p","torrent","download","downloader","aria2","yt-dlp","youtube-dl","video-downloader","file-sharing","networking","network-tools","port-scanner","packet","http-client","crawler","scraper","web-scraping","spider"});
        CAT_RULES.put("🔐 安全与隐私", new String[]{"security","hacking","pentest","penetration-testing","vulnerability","exploit","cryptography","password","password-manager","encryption","malware","forensics","ctf","osint","privacy","adblock","ad-blocker","firewall","antivirus","scanner","fuzzing","reverse-engineering","decompiler","activator","kms","crack","bypass","authentication","oauth","jwt","2fa","totp","secrets","sast","dast"});
        CAT_RULES.put("📱 移动开发", new String[]{"android","ios","flutter","react-native","kotlin","swift","mobile","apk","xposed","magisk","termux","compose","swiftui","android-app","ios-app","mobile-app","harmonyos","uniapp","taro","capacitor","cordova","ionic","mobile-development","android-library","android-ui"});
        CAT_RULES.put("🌐 前端开发", new String[]{"frontend","front-end","react","vue","angular","css","html","ui","ux","component","components","ui-components","tailwind","tailwindcss","nextjs","nuxt","svelte","webpack","vite","javascript","typescript","web-framework","design-system","icons","animation","chart","charts","data-visualization","markdown-editor","rich-text-editor","web-components","css-framework","ui-library","responsive","pwa","threejs","webgl","canvas"});
        CAT_RULES.put("⚙️ 后端开发", new String[]{"backend","back-end","api","rest","rest-api","graphql","server","microservices","spring","spring-boot","django","flask","fastapi","laravel","rails","nodejs","node","golang","go","rust","web-framework","orm","websocket","rpc","grpc","message-queue","queue","bot","telegram-bot","discord-bot","wechat","sdk","framework","library","http-server","web-server","api-framework","serverless","lambda","middleware","routing"});
        CAT_RULES.put("🗄️ 数据库与数据", new String[]{"database","sql","nosql","redis","mysql","postgresql","postgres","mongodb","sqlite","data","dataset","datasets","analytics","big-data","spark","kafka","etl","pandas","data-science","data-analysis","search-engine","elasticsearch","vector-database","storage","backup","data-pipeline","data-visualization","bi","olap","timeseries","time-series","data-engineering","db","kv-store","cache","caching"});
        CAT_RULES.put("☁️ 系统与运维", new String[]{"docker","kubernetes","k8s","devops","linux","terminal","shell","monitoring","deployment","ci-cd","infrastructure","cloud","self-hosted","homelab","nas","operating-system","kernel","compiler","virtual-machine","emulator","raspberry-pi","iot","embedded","system","sysadmin","ansible","terraform","prometheus","grafana","nginx","web-server","container","virtualization","hypervisor","firmware","bootloader"});
        CAT_RULES.put("🛠️ 开发工具", new String[]{"cli","command-line","cli-tool","developer-tools","devtools","editor","code-editor","text-editor","ide","git","github","debug","debugging","testing","test","linting","formatter","bundler","build-tool","package-manager","terminal","shell","zsh","vim","neovim","vscode","visual-studio-code","plugin","extension","dev-tool","productivity-tool","code-generator","scaffolding","boilerplate","starter","template","dotfiles","configuration"});
        CAT_RULES.put("🎮 游戏开发", new String[]{"game","games","gaming","unity","unreal","unreal-engine","godot","minecraft","game-engine","rpg","fps","steam","emulator","retro-gaming","game-development","2d-game","3d-game","pygame","phaser","roguelike","mmorpg","game-server","cheat","trainer"});
        CAT_RULES.put("🎨 设计与多媒体", new String[]{"design","image","video","audio","music","photo","image-editor","video-editor","drawing","3d","blender","ffmpeg","media","media-player","video-player","music-player","streaming","wallpaper","font","fonts","color","svg","rendering","camera","screenshot","screen-recording","recording","photo-editor","graphic-design","illustration","icon","icons","ui-design","figma","photoshop","painting","whiteboard","diagram"});
        CAT_RULES.put("🔗 区块链与金融", new String[]{"blockchain","crypto","cryptocurrency","bitcoin","ethereum","web3","smart-contract","smart-contracts","defi","nft","wallet","solana","trading","finance","stock","quant","quantitative","trading-bot","exchange","defi-protocol","solidity","evm","token","mining","payment","fintech","banking","investment"});
        CAT_RULES.put("💼 办公与效率", new String[]{"productivity","note","notes","note-taking","todo","task-management","office","pdf","ebook","rss","reader","email","calendar","document","documents","markdown","wiki","knowledge-base","bookmark","bookmarks","converter","file-converter","office-documents","word","excel","spreadsheet","presentation","crm","erp","invoice","accounting","project-management","collaboration","chat","messaging","instant-messaging","social","forum","blog","cms","content-management"});
        CAT_RULES.put("🧰 实用工具", new String[]{"tool","tools","utility","utilities","file","files","file-manager","generator","manager","desktop","windows","macos","browser","clipboard","launcher","keyboard","weather","clock","timer","reminder","map","maps","health","fitness","recipe","comic","manga","anime","movie","movies","tv","podcast","radio","remote-desktop","remote-control","file-transfer","cloud-storage","screen-sharing","activator","windows-tools","system-tools","cleanup","optimizer"});
        CAT_DESC.put("🤖 AI 大模型", "大模型本身与训练/推理技术，适合跟进前沿、本地跑模型");
        CAT_DESC.put("🧠 AI 应用与智能体", "用 AI 做的应用、智能体和自动化工具，拿来就能用");
        CAT_DESC.put("📚 学习资源", "教程、清单、路线图类项目，适合系统学习和查漏补缺");
        CAT_DESC.put("🌍 网络代理与下载", "代理、下载、抓取与网络工具类项目，实用性强");
        CAT_DESC.put("🔐 安全与隐私", "安全工具与隐私保护类项目，适合学习攻防");
        CAT_DESC.put("📱 移动开发", "安卓/iOS/跨平台项目，适合找现成 App 和开发框架");
        CAT_DESC.put("🌐 前端开发", "网页界面、组件库与前端框架类项目");
        CAT_DESC.put("⚙️ 后端开发", "服务端、接口与机器人/自动化类项目");
        CAT_DESC.put("🗄️ 数据库与数据", "数据库、数据处理与分析类项目");
        CAT_DESC.put("☁️ 系统与运维", "系统、容器、部署运维类项目，适合折腾服务器和自建服务");
        CAT_DESC.put("🛠️ 开发工具", "编辑器、命令行、Git 与提效工具，程序员日常装备");
        CAT_DESC.put("🎮 游戏开发", "游戏、引擎与模拟器类项目");
        CAT_DESC.put("🎨 设计与多媒体", "图片、视频、音频与设计工具类项目");
        CAT_DESC.put("🔗 区块链与金融", "区块链、交易与金融量化类项目");
        CAT_DESC.put("💼 办公与效率", "笔记、文档、办公协作与效率工具");
        CAT_DESC.put("🧰 实用工具", "日常小工具，装上就能用");
    }

    static final Map<String, Integer> LANG_COLOR = new HashMap<>();
    static {
        LANG_COLOR.put("Python", 0xFF3572A5); LANG_COLOR.put("JavaScript", 0xFFF1E05A);
        LANG_COLOR.put("TypeScript", 0xFF3178C6); LANG_COLOR.put("Java", 0xFFB07219);
        LANG_COLOR.put("Go", 0xFF00ADD8); LANG_COLOR.put("Rust", 0xFFDEA584);
        LANG_COLOR.put("C++", 0xFFF34B7D); LANG_COLOR.put("C", 0xFFAAAAAA);
        LANG_COLOR.put("C#", 0xFF178600); LANG_COLOR.put("PHP", 0xFF4F5D95);
        LANG_COLOR.put("Ruby", 0xFF701516); LANG_COLOR.put("Swift", 0xFFF05138);
        LANG_COLOR.put("Kotlin", 0xFFA97BFF); LANG_COLOR.put("Dart", 0xFF00B4AB);
        LANG_COLOR.put("Shell", 0xFF89E051); LANG_COLOR.put("HTML", 0xFFE34C26);
        LANG_COLOR.put("CSS", 0xFF563D7C); LANG_COLOR.put("Vue", 0xFF41B883);
        LANG_COLOR.put("Jupyter Notebook", 0xFFDA5B0B); LANG_COLOR.put("Markdown", 0xFF083FA1);
    }

    // ---------------- 状态 ----------------
    final List<Repo> pool = new ArrayList<>();
    final LinkedHashMap<String, Repo> favorites = new LinkedHashMap<>();
    final List<Repo> history = new ArrayList<>();
    List<Repo> searchResults = null;
    String currentTab = "home", sortMode = "综合推荐", filterCat = "全部", filterLang = "全部语言";
    String searchHint = "";
    int showLimit = 30;
    boolean refreshing = false;
    long updatedAt = 0;

    FrameLayout content;
    LinearLayout navBar;
    SharedPreferences prefs;
    final Map<String, Bitmap> avatarCache = new HashMap<>();
    final Map<String, String> transCache = new HashMap<>();   // fullName -> 中文简介
    final Set<String> translating = new HashSet<>();
    int activeTrans = 0;
    final Set<String> avatarLoading = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("ghreader", MODE_PRIVATE);
        loadLocal();
        loadPool();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(0, statusBarHeight(), 0, 0);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(0xFF010409);
        navBar.setPadding(dp(6), dp(6), dp(6), dp(10));
        root.addView(navBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        buildNav();
        showTab("home");

        // 缓存超过 6 小时自动在后台刷新一次
        if (System.currentTimeMillis() - updatedAt > 6 * 3600 * 1000L) refreshPool(false);
    }

    // ---------------- 导航 ----------------
    void buildNav() {
        navBar.removeAllViews();
        String[][] tabs = {{"home", "🔥 推荐"}, {"cats", "🗂️ 分类"}, {"search", "🔍 搜索"}, {"favs", "⭐ 收藏"}, {"settings", "⚙️ 设置"}};
        for (String[] t : tabs) {
            TextView b = tv(t[1], 14, currentTab.equals(t[0]) ? TEXT : SUB, currentTab.equals(t[0]));
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(4), dp(10), dp(4), dp(10));
            if (currentTab.equals(t[0])) b.setBackground(round(CARD2, 12));
            b.setOnClickListener(v -> { showLimit = 30; showTab(t[0]); });
            navBar.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    void showTab(String tab) {
        currentTab = tab;
        buildNav();
        content.removeAllViews();
        View page;
        switch (tab) {
            case "cats": page = catsPage(); break;
            case "search": page = searchPage(); break;
            case "favs": page = favsPage(); break;
            case "settings": page = settingsPage(); break;
            default: page = homePage();
        }
        content.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    ScrollView scrollPage(LinearLayout inner) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(14), dp(12), dp(14), dp(20));
        sv.addView(inner);
        return sv;
    }

    // ---------------- 推荐页 ----------------
    View homePage() {
        LinearLayout page = new LinearLayout(this);
        // 头部
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF1F3A6E, 0xFF3B2A6E});
        gd.setCornerRadius(dp(16));
        head.setBackground(gd);
        head.setPadding(dp(16), dp(16), dp(16), dp(14));
        head.addView(tv("GitHub 优选 📖", 24, TEXT, true));
        TextView sub = tv("从 GitHub 全站热门项目里，按内容自动分类、按人气排序，挑出值得你阅读和访问的项目。",
                13, 0xFFC9D4E8, false);
        sub.setPadding(0, dp(6), 0, dp(8));
        head.addView(sub);
        String when = updatedAt > 0 ? "数据更新于 " + relTime(updatedAt) : "内置精选数据，点刷新获取最新";
        TextView meta = tv("已收录 " + pool.size() + " 个热门项目 · " + when, 12, GOLD, false);
        head.addView(meta);
        TextView refresh = chip(refreshing ? "⏳ 正在获取最新项目…" : "🔄 刷新热门项目", ACCENT, TEXT);
        refresh.setOnClickListener(v -> refreshPool(true));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(10);
        head.addView(refresh, rp);
        page.addView(head);

        List<Repo> sorted = sortedPool();
        if (!sorted.isEmpty()) {
            page.addView(sectionTitle("🏆 今日精选 · 最值得先看"));
            String[] medals = {"🥇", "🥈", "🥉"};
            for (int i = 0; i < Math.min(3, sorted.size()); i++)
                page.addView(repoCard(sorted.get(i), medals[i] + " 第" + (i + 1) + "名", true));
        }

        page.addView(sectionTitle("🔥 热门项目榜"));
        page.addView(sortChips());
        int n = Math.min(showLimit, sorted.size());
        for (int i = 0; i < n; i++) page.addView(repoCard(sorted.get(i), "#" + (i + 1), false));
        if (sorted.size() > n) page.addView(loadMoreBtn(() -> { showLimit += 30; showTab(currentTab); }));
        page.addView(footNote());
        return scrollPage(page);
    }

    // ---------------- 分类页 ----------------
    View catsPage() {
        LinearLayout page = new LinearLayout(this);
        page.addView(tv("🗂️ 按内容自动分类（16 类）", 22, TEXT, true));
        TextView hint = tv("每个项目都由 App 根据它的标签、名称和简介自动归类，点分类只看这一类。",
                13, SUB, false);
        hint.setPadding(0, dp(6), 0, dp(12));
        page.addView(hint);

        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("全部", pool.size());
        for (String c : CAT_RULES.keySet()) counts.put(c, 0);
        for (Repo r : pool) counts.put(r.category, counts.getOrDefault(r.category, 0) + 1);

        List<String> cats = new ArrayList<>(counts.keySet());
        for (int i = 0; i < cats.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 2, cats.size()); j++) {
                String c = cats.get(j);
                boolean sel = filterCat.equals(c);
                TextView b = tv(c + "\n" + counts.get(c) + " 个项目", 14, sel ? TEXT : SUB, sel);
                b.setGravity(Gravity.CENTER);
                b.setPadding(dp(6), dp(12), dp(6), dp(12));
                b.setBackground(round(sel ? ACCENT : CARD, 12));
                b.setOnClickListener(v -> { filterCat = c; showLimit = 30; showTab("cats"); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(b, lp);
            }
            if (cats.size() % 2 == 1 && i + 1 >= cats.size()) {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            }
            page.addView(row);
        }

        if (!filterCat.equals("全部") && CAT_DESC.containsKey(filterCat)) {
            TextView d = tv("💡 " + CAT_DESC.get(filterCat), 13, GOLD, false);
            d.setPadding(dp(4), dp(10), dp(4), 0);
            page.addView(d);
        }

        // 语言筛选
        page.addView(sectionTitle("按编程语言筛选"));
        page.addView(langChips());

        List<Repo> list = new ArrayList<>();
        for (Repo r : sortedPool()) {
            if (!filterCat.equals("全部") && !r.category.equals(filterCat)) continue;
            if (!filterLang.equals("全部语言") && !filterLang.equals(r.language)) continue;
            list.add(r);
        }
        page.addView(sectionTitle(filterCat + " · 共 " + list.size() + " 个（" + sortMode + "）"));
        page.addView(sortChips());
        if (list.isEmpty()) page.addView(emptyHint("这一类暂时没有项目，点推荐页右上角刷新试试。"));
        int n = Math.min(showLimit, list.size());
        for (int i = 0; i < n; i++) page.addView(repoCard(list.get(i), "#" + (i + 1), false));
        if (list.size() > n) page.addView(loadMoreBtn(() -> { showLimit += 30; showTab(currentTab); }));
        return scrollPage(page);
    }

    // ---------------- 搜索页 ----------------
    View searchPage() {
        LinearLayout page = new LinearLayout(this);
        page.addView(tv("🔍 搜索 GitHub 项目", 22, TEXT, true));
        TextView hint = tv("直接搜 GitHub 全站（按 Star 人气排序），英文关键词效果最好。结果同样会自动分类。",
                13, SUB, false);
        hint.setPadding(0, dp(6), 0, dp(12));
        page.addView(hint);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        EditText input = new EditText(this);
        input.setHint("例如：ai agent / android / clash");
        input.setHintTextColor(SUB);
        input.setTextColor(TEXT);
        input.setTextSize(15);
        input.setSingleLine(true);
        input.setBackground(round(CARD, 12));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView go = chip("搜索", ACCENT, TEXT);
        go.setPadding(dp(18), dp(12), dp(18), dp(12));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.leftMargin = dp(8);
        row.addView(go, gp);
        page.addView(row);
        go.setOnClickListener(v -> {
            String q = input.getText().toString().trim();
            if (q.isEmpty()) { toast("先输入关键词"); return; }
            doSearch(q);
        });

        page.addView(sectionTitle("热门搜索词（点一下直接搜）"));
        String[] hot = {"ai agent", "llm", "android app", "clash", "rust", "python tools",
                "awesome", "self-hosted", "downloader", "chatgpt", "flutter", "security tools"};
        LinearLayout wrap = null;
        for (int i = 0; i < hot.length; i++) {
            if (i % 3 == 0) {
                wrap = new LinearLayout(this);
                wrap.setOrientation(LinearLayout.HORIZONTAL);
                page.addView(wrap);
            }
            String kw = hot[i];
            TextView c = chip(kw, CARD, TEXT);
            c.setGravity(Gravity.CENTER);
            c.setOnClickListener(v -> { input.setText(kw); doSearch(kw); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            wrap.addView(c, lp);
        }

        if (!searchHint.isEmpty()) {
            TextView h = tv(searchHint, 13, GOLD, false);
            h.setPadding(dp(4), dp(14), dp(4), dp(4));
            page.addView(h);
        }
        if (searchResults != null) {
            for (int i = 0; i < searchResults.size(); i++)
                page.addView(repoCard(searchResults.get(i), "#" + (i + 1), false));
            if (searchResults.isEmpty()) page.addView(emptyHint("没搜到，换个英文关键词试试。"));
        }
        return scrollPage(page);
    }

    // ---------------- 收藏页 ----------------
    View favsPage() {
        LinearLayout page = new LinearLayout(this);
        page.addView(tv("⭐ 我的收藏", 22, TEXT, true));
        TextView hint = tv("收藏和看过的项目都存在手机本地，断网也能打开列表。", 13, SUB, false);
        hint.setPadding(0, dp(6), 0, dp(8));
        page.addView(hint);
        if (favorites.isEmpty()) page.addView(emptyHint("还没有收藏。在项目详情里点「⭐ 收藏」就会出现在这里。"));
        List<Repo> favs = new ArrayList<>(favorites.values());
        Collections.reverse(favs);
        for (Repo r : favs) page.addView(repoCard(r, "⭐", false));

        page.addView(sectionTitle("🕘 最近看过"));
        if (history.isEmpty()) page.addView(emptyHint("你打开过的项目会出现在这里，方便回头再看。"));
        for (Repo r : history) page.addView(repoCard(r, "", false));
        return scrollPage(page);
    }

    // ---------------- 项目卡片 ----------------
    View repoCard(Repo r, String rank, boolean big) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(big ? CARD2 : CARD, 14));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView av = new ImageView(this);
        int avSize = dp(big ? 48 : 40);
        av.setLayoutParams(new LinearLayout.LayoutParams(avSize, avSize));
        av.setBackground(round(CARD2, 10));
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        loadAvatar(r, av);
        top.addView(av);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(10), 0, dp(6), 0);
        TextView name = tv(r.fullName, big ? 17 : 15, ACCENT, true);
        name.setSingleLine(true);
        titles.addView(name);
        TextView cat = tv(r.category + (r.category2.isEmpty() ? "" : " · " + r.category2) + (favorites.containsKey(r.fullName) ? "  ⭐已收藏" : ""),
                12, GOLD, false);
        titles.addView(cat);
        top.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (rank != null && !rank.isEmpty()) {
            TextView rk = tv(rank, big ? 14 : 13, GOLD, true);
            top.addView(rk);
        }
        card.addView(top);

        if (!r.desc.isEmpty()) {
            TextView d = tv(r.desc, 12, SUB, false);
            d.setMaxLines(2);
            d.setPadding(0, dp(8), 0, 0);
            card.addView(d);
        }
        // 中文介绍：这个项目是干什么的（缓存译文 > 本地术语翻译 > 后台在线翻译后刷新）
        TextView zh = tv(purposeLine(r), 13, 0xFF7EE2A0, false);
        zh.setMaxLines(big ? 3 : 2);
        zh.setPadding(0, dp(6), 0, 0);
        zh.setLineSpacing(0, 1.2f);
        zh.setTag(r.fullName);
        card.addView(zh);
        maybeTranslateDesc(r, zh);

        // 推荐理由
        List<String> reasons = reasons(r);
        if (!reasons.isEmpty()) {
            LinearLayout rr = new LinearLayout(this);
            rr.setOrientation(LinearLayout.HORIZONTAL);
            rr.setPadding(0, dp(8), 0, 0);
            for (String s : reasons) {
                TextView c = chip(s, 0xFF2A2118, GOLD);
                c.setTextSize(11);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cp.rightMargin = dp(6);
                rr.addView(c, cp);
            }
            card.addView(rr);
        }

        // 数据行
        StringBuilder meta = new StringBuilder();
        meta.append("⭐ ").append(fmt(r.stars)).append("   🍴 ").append(fmt(r.forks));
        if (!r.language.isEmpty()) meta.append("   ● ").append(r.language);
        long pushed = parseDate(r.pushedAt);
        if (pushed > 0) meta.append("   更新 ").append(relTime(pushed));
        TextView m = tv(meta.toString(), 12, SUB, false);
        m.setPadding(0, dp(8), 0, 0);
        card.addView(m);

        card.setOnClickListener(v -> showDetail(r));
        return card;
    }

    List<String> reasons(Repo r) {
        List<String> out = new ArrayList<>();
        if (r.flags.contains("rising")) out.add("📈 近期火爆");
        if (r.stars >= 100000) out.add("🔥 人气王");
        else if (r.stars >= 50000) out.add("🔥 超高人气");
        long pushed = parseDate(r.pushedAt);
        if (pushed > 0 && System.currentTimeMillis() - pushed < 7L * 86400000)
            out.add("🛠️ 活跃维护");
        if (r.forks >= 20000) out.add("♻️ 被广泛复用");
        if (r.category.startsWith("📚")) out.add("📖 适合阅读学习");
        if (out.size() > 3) out = out.subList(0, 3);
        return out;
    }

    View sortChips() {
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] modes = {"综合推荐", "Star 最高", "Fork 最多", "最近更新", "最新发布"};
        for (String m : modes) {
            boolean sel = sortMode.equals(m);
            TextView c = chip(m, sel ? ACCENT : CARD, sel ? TEXT : SUB);
            c.setOnClickListener(v -> { sortMode = m; showLimit = 30; showTab(currentTab); });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.rightMargin = dp(8);
            row.addView(c, cp);
        }
        hsv.addView(row);
        return hsv;
    }

    View langChips() {
        Map<String, Integer> lc = new HashMap<>();
        for (Repo r : pool) if (!r.language.isEmpty())
            lc.put(r.language, lc.getOrDefault(r.language, 0) + 1);
        List<Map.Entry<String, Integer>> es = new ArrayList<>(lc.entrySet());
        es.sort((a, b) -> b.getValue() - a.getValue());
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        List<String> langs = new ArrayList<>();
        langs.add("全部语言");
        for (int i = 0; i < Math.min(12, es.size()); i++) langs.add(es.get(i).getKey());
        for (String l : langs) {
            boolean sel = filterLang.equals(l);
            TextView c = chip(l, sel ? GREEN : CARD, sel ? Color.BLACK : SUB);
            c.setOnClickListener(v -> { filterLang = l; showLimit = 30; showTab("cats"); });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.rightMargin = dp(8);
            row.addView(c, cp);
        }
        hsv.addView(row);
        return hsv;
    }

    // ---------------- 详情页 ----------------
    void showDetail(Repo r) {
        addHistory(r);
        content.removeAllViews();
        LinearLayout page = new LinearLayout(this);

        TextView back = chip("‹ 返回", CARD, TEXT);
        back.setOnClickListener(v -> showTab(currentTab));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        page.addView(back, bp);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, dp(14), 0, 0);
        ImageView av = new ImageView(this);
        av.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        av.setBackground(round(CARD2, 12));
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        loadAvatar(r, av);
        head.addView(av);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(12), 0, 0, 0);
        titles.addView(tv(r.name(), 22, TEXT, true));
        titles.addView(tv("作者 " + r.owner() + " · " + r.category + (r.category2.isEmpty() ? "" : " · " + r.category2), 13, SUB, false));
        head.addView(titles);
        page.addView(head);

        if (!r.desc.isEmpty()) {
            TextView d = tv(r.desc, 14, SUB, false);
            d.setPadding(0, dp(12), 0, 0);
            page.addView(d);
            // AI 中文翻译卡
            LinearLayout zhBox = new LinearLayout(this);
            zhBox.setOrientation(LinearLayout.VERTICAL);
            zhBox.setBackground(round(0xFF12233A, 14));
            zhBox.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams zbp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            zbp.topMargin = dp(10);
            zhBox.setLayoutParams(zbp);
            zhBox.addView(tv("🤖 AI 中文翻译 · 这个项目是干什么的", 14, ACCENT, true));
            String cached = transCache.get(r.fullName);
            TextView zhText = tv(cached != null ? cached : purposeLine(r), 15, TEXT, false);
            zhText.setPadding(0, dp(6), 0, 0);
            zhText.setLineSpacing(0, 1.3f);
            zhBox.addView(zhText);
            TextView zhBtn = chip(cached != null ? "🔄 重新翻译" : "🤖 用 AI 翻译简介", ACCENT, TEXT);
            LinearLayout.LayoutParams zbb = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            zbb.topMargin = dp(10);
            zhBox.addView(zhBtn, zbb);
            zhBtn.setOnClickListener(v -> {
                zhBtn.setText("⏳ 正在翻译…");
                translateDescNow(r, zh -> {
                    if (zh != null) { zhText.setText(zh); zhBtn.setText("🔄 重新翻译"); }
                    else {
                        zhText.setText(purposeLine(r)
                                + "\n（在线翻译暂时连不上，已用内置编程术语词库翻译；检查网络/代理后可重试）");
                        zhBtn.setText("🤖 用 AI 翻译简介");
                    }
                });
            });
            page.addView(zhBox);
            if (cached == null) maybeTranslateDesc(r, zhText);
        }

        // 中文速览
        LinearLayout intro = new LinearLayout(this);
        intro.setOrientation(LinearLayout.VERTICAL);
        intro.setBackground(round(0xFF14261A, 14));
        intro.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ip.topMargin = dp(14);
        intro.setLayoutParams(ip);
        intro.addView(tv("🇨🇳 中文速览 · " + recommendLevel(r), 15, GREEN, true));
        TextView introText = tv(chineseIntro(r), 14, TEXT, false);
        introText.setPadding(0, dp(6), 0, 0);
        introText.setLineSpacing(0, 1.25f);
        intro.addView(introText);
        page.addView(intro);

        // 数据格
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setPadding(0, dp(14), 0, 0);
        stats.addView(statBox("⭐ Star", fmt(r.stars)));
        stats.addView(statBox("🍴 Fork", fmt(r.forks)));
        stats.addView(statBox("👀 关注", fmt(r.watchers)));
        stats.addView(statBox("🐛 问题", fmt(r.issues)));
        page.addView(stats);

        StringBuilder info = new StringBuilder();
        if (!r.language.isEmpty()) info.append("主要语言：").append(r.language).append("\n");
        if (!r.license.isEmpty() && !"NOASSERTION".equals(r.license))
            info.append("开源协议：").append(r.license).append("\n");
        long created = parseDate(r.createdAt), pushed = parseDate(r.pushedAt);
        if (created > 0) info.append("创建时间：").append(dateStr(created))
                .append("（").append(relTime(created)).append("）\n");
        if (pushed > 0) info.append("最近更新：").append(dateStr(pushed))
                .append("（").append(relTime(pushed)).append("）");
        if (info.length() > 0) {
            TextView iv = tv(info.toString().trim(), 13, SUB, false);
            iv.setPadding(dp(2), dp(12), dp(2), 0);
            iv.setLineSpacing(0, 1.3f);
            page.addView(iv);
        }

        if (!r.topics.isEmpty()) {
            page.addView(sectionTitle("🏷️ 项目标签"));
            LinearLayout wrap = null;
            for (int i = 0; i < Math.min(12, r.topics.size()); i++) {
                if (i % 3 == 0) {
                    wrap = new LinearLayout(this);
                    wrap.setOrientation(LinearLayout.HORIZONTAL);
                    page.addView(wrap);
                }
                TextView c = chip("#" + Translator.translateTopic(r.topics.get(i)), CARD, ACCENT);
                c.setGravity(Gravity.CENTER);
                String topic = r.topics.get(i);
                c.setOnClickListener(v -> { currentTab = "search"; doSearch("topic:" + topic); });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                cp.setMargins(dp(3), dp(3), dp(3), dp(3));
                wrap.addView(c, cp);
            }
        }

        // 操作按钮
        page.addView(sectionTitle("操作"));
        LinearLayout actions1 = new LinearLayout(this);
        actions1.setOrientation(LinearLayout.HORIZONTAL);
        boolean faved = favorites.containsKey(r.fullName);
        TextView favBtn = actionBtn(faved ? "⭐ 已收藏" : "☆ 收藏", faved ? GOLD : CARD,
                faved ? Color.BLACK : TEXT);
        favBtn.setOnClickListener(v -> { toggleFav(r); showDetail(r); });
        actions1.addView(favBtn, actionLp());
        TextView openBtn = actionBtn("🌐 在 GitHub 打开", ACCENT, TEXT);
        openBtn.setOnClickListener(v -> openUrl(r.htmlUrl));
        actions1.addView(openBtn, actionLp());
        page.addView(actions1);

        LinearLayout actions2 = new LinearLayout(this);
        actions2.setOrientation(LinearLayout.HORIZONTAL);
        TextView copyBtn = actionBtn("🔗 复制链接", CARD, TEXT);
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("github", r.htmlUrl));
            toast("链接已复制");
        });
        actions2.addView(copyBtn, actionLp());
        TextView shareBtn = actionBtn("📤 分享项目", CARD, TEXT);
        shareBtn.setOnClickListener(v -> {
            Intent it = new Intent(Intent.ACTION_SEND);
            it.setType("text/plain");
            it.putExtra(Intent.EXTRA_TEXT, r.fullName + "（⭐" + fmt(r.stars) + "）\n"
                    + r.desc + "\n" + r.htmlUrl);
            startActivity(Intent.createChooser(it, "分享项目"));
        });
        actions2.addView(shareBtn, actionLp());
        if (!r.homepage.isEmpty() && r.homepage.startsWith("http")) {
            TextView homeBtn = actionBtn("🏠 官网", CARD, TEXT);
            homeBtn.setOnClickListener(v -> openUrl(r.homepage));
            actions2.addView(homeBtn, actionLp());
        }
        page.addView(actions2);

        // README 阅读
        page.addView(sectionTitle("📖 项目说明（README）"));
        LinearLayout readmeBox = new LinearLayout(this);
        readmeBox.setOrientation(LinearLayout.VERTICAL);
        readmeBox.setBackground(round(CARD, 14));
        readmeBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView readmeText = tv("点下面按钮，在 App 内直接阅读这个项目的说明文档（英文原文，已去掉图片和杂乱符号）。",
                13, SUB, false);
        readmeText.setLineSpacing(0, 1.3f);
        readmeBox.addView(readmeText);
        TextView loadBtn = chip("📖 加载并阅读 README", ACCENT, TEXT);
        LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lbp.topMargin = dp(10);
        readmeBox.addView(loadBtn, lbp);
        TextView transBtn = chip("🤖 AI 翻译 README 为中文", 0xFF1F6F43, TEXT);
        transBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams tbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbp.topMargin = dp(8);
        readmeBox.addView(transBtn, tbp);
        final String[] readmeRaw = {null};
        transBtn.setOnClickListener(v -> {
            if (readmeRaw[0] == null) return;
            transBtn.setText("⏳ 正在翻译（长文分段进行）…");
            translateLongText(readmeRaw[0], (done, total, text) -> {
                readmeText.setText(text + (done < total
                        ? "\n\n⏳ 已翻译 " + done + "/" + total + " 段…" : ""));
                if (done >= total) transBtn.setText("✅ 已翻译为中文（点此重新翻译）");
            });
        });
        loadBtn.setOnClickListener(v -> {
            loadBtn.setText("⏳ 正在加载…");
            loadReadme(r, text -> {
                if (text == null) {
                    readmeText.setText("加载失败：可能是网络问题，或 GitHub 未登录接口限流（每小时有限）。稍后再试，或点「在 GitHub 打开」直接看。");
                    loadBtn.setText("🔄 重新加载 README");
                } else {
                    readmeText.setTextColor(TEXT);
                    readmeText.setTextSize(14);
                    readmeText.setText(text);
                    readmeRaw[0] = text;
                    loadBtn.setVisibility(View.GONE);
                    transBtn.setVisibility(View.VISIBLE);
                }
            });
        });
        page.addView(readmeBox);
        page.addView(footNote());

        content.addView(scrollPage(page), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    LinearLayout statBox(String label, String value) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(CARD, 12));
        b.setPadding(dp(6), dp(10), dp(6), dp(10));
        b.addView(tv(value, 16, TEXT, true));
        TextView l = tv(label, 11, SUB, false);
        l.setGravity(Gravity.CENTER);
        b.addView(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        return b;
    }

    TextView actionBtn(String s, int bg, int fg) {
        TextView b = tv(s, 14, fg, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(8), dp(13), dp(8), dp(13));
        b.setBackground(round(bg, 12));
        return b;
    }

    LinearLayout.LayoutParams actionLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        return lp;
    }

    String recommendLevel(Repo r) {
        if (r.score >= 115) return "★★★★★ 强烈推荐";
        if (r.score >= 100) return "★★★★☆ 值得一读";
        if (r.score >= 85) return "★★★☆☆ 可以看看";
        return "★★☆☆☆ 按需了解";
    }

    String chineseIntro(Repo r) {
        String cat = r.category.replaceAll("^[^\\u4e00-\\u9fa5]+", "");
        StringBuilder sb = new StringBuilder();
        sb.append("这是一个「").append(cat).append("」方向的项目");
        if (!r.language.isEmpty()) sb.append("，主要用 ").append(r.language).append(" 开发");
        sb.append("。");
        if (r.stars >= 100000) sb.append("它已收获 ").append(fmt(r.stars))
                .append(" 个 Star，属于 GitHub 顶流项目，几乎是这个方向的代表作。");
        else if (r.stars >= 30000) sb.append("它已收获 ").append(fmt(r.stars))
                .append(" 个 Star，是非常受欢迎的热门项目。");
        else if (r.stars >= 5000) sb.append("它已收获 ").append(fmt(r.stars))
                .append(" 个 Star，人气不错。");
        else sb.append("它目前有 ").append(fmt(r.stars)).append(" 个 Star。");
        if (r.flags.contains("rising"))
            sb.append("而且它是最近一个多月新出现就迅速走红的项目，值得抢先了解。");
        long pushed = parseDate(r.pushedAt);
        if (pushed > 0 && System.currentTimeMillis() - pushed < 30L * 86400000)
            sb.append("作者最近还在持续更新维护，不用担心没人管。");
        else if (pushed > 0 && System.currentTimeMillis() - pushed > 365L * 86400000)
            sb.append("注意：它已经一年多没更新了，阅读学习没问题，实际使用要谨慎。");
        String d = CAT_DESC.get(r.category);
        if (d != null) sb.append(d).append("。");
        return sb.toString();
    }

    // ---------------- 分类与评分 ----------------
    void classify(Repo r) {
        List<String> topics = new ArrayList<>();
        for (String t : r.topics) topics.add(t.toLowerCase(Locale.ROOT));
        String nameLower = r.fullName.toLowerCase(Locale.ROOT);
        String nameTokens = " " + nameLower.replace('-', ' ').replace('_', ' ')
                .replace('/', ' ') + " ";
        String desc = " " + r.desc.toLowerCase(Locale.ROOT) + " ";

        Map<String, Integer> scores = new LinkedHashMap<>();
        for (Map.Entry<String, String[]> e : CAT_RULES.entrySet()) {
            int s = 0;
            for (String kw : e.getValue()) {
                String k = kw.replace('-', ' ');
                if (topics.contains(kw)) s += 6;                    // 标签精确命中，最可信
                else {
                    for (String t : topics) if (t.contains(kw)) { s += 3; break; }
                }
                if (nameTokens.contains(" " + k + " ")) s += 5;     // 名字里有这个词
                else if (nameLower.contains(kw)) s += 2;
                if (desc.contains(" " + k + " ") || desc.contains(" " + k + "s "))
                    s += k.contains(" ") ? 3 : 1;                   // 简介短语命中
            }
            scores.put(e.getKey(), s);
        }
        // 强信号修正：清单/教程类不管讲什么主题，本质都是学习资源
        if (topics.contains("awesome-list") || topics.contains("awesome")
                || nameLower.contains("/awesome") || nameLower.contains("awesome-"))
            scores.put("📚 学习资源", scores.get("📚 学习资源") + 15);
        if (topics.contains("list") || topics.contains("lists")
                || topics.contains("curated-list"))
            scores.put("📚 学习资源", scores.get("📚 学习资源") + 8);
        // 语言弱信号（只做参考，不压过内容信号）
        String langCat = null;
        if ("Jupyter Notebook".equals(r.language)) langCat = "🤖 AI 大模型";
        else if ("Kotlin".equals(r.language) || "Swift".equals(r.language)
                || "Dart".equals(r.language)) langCat = "📱 移动开发";
        else if ("Vue".equals(r.language) || "CSS".equals(r.language)
                || "HTML".equals(r.language)) langCat = "🌐 前端开发";
        else if ("Shell".equals(r.language)) langCat = "☁️ 系统与运维";
        else if ("Markdown".equals(r.language)) langCat = "📚 学习资源";
        else if ("Solidity".equals(r.language)) langCat = "🔗 区块链与金融";
        if (langCat != null) scores.put(langCat, scores.get(langCat) + 3);

        String best = "🧰 实用工具", second = "";
        int bestScore = 0, secondScore = 0;
        for (Map.Entry<String, Integer> e : scores.entrySet()) {
            if (e.getValue() > bestScore) {
                second = best; secondScore = bestScore;
                best = e.getKey(); bestScore = e.getValue();
            } else if (e.getValue() > secondScore) {
                second = e.getKey(); secondScore = e.getValue();
            }
        }
        if (bestScore == 0) { best = langCat != null ? langCat : "🧰 实用工具"; second = ""; }
        r.category = best;
        r.category2 = (secondScore >= 8 && secondScore >= bestScore * 0.55
                && !second.equals(best)) ? second : "";
        r.score = computeScore(r);
    }

    double computeScore(Repo r) {
        double s = Math.log10(r.stars + 1) * 16 + Math.log10(r.forks + 1) * 6;
        long now = System.currentTimeMillis();
        long pushed = parseDate(r.pushedAt);
        if (pushed > 0) {
            long days = (now - pushed) / 86400000L;
            if (days < 7) s += 8; else if (days < 30) s += 5; else if (days < 90) s += 2;
            else if (days > 365) s -= 6;
        }
        long created = parseDate(r.createdAt);
        if (created > 0) {
            long ageDays = Math.max(1, (now - created) / 86400000L);
            if (ageDays < 90 && r.stars > 500) {
                // 新项目涨星速度越快，推荐分越高
                double perDay = (double) r.stars / ageDays;
                s += Math.min(14, perDay / 60.0);
            }
        }
        if (r.flags.contains("rising")) s += 4;
        return s;
    }

    List<Repo> sortedPool() {
        List<Repo> list = new ArrayList<>(pool);
        Comparator<Repo> cmp;
        switch (sortMode) {
            case "Star 最高": cmp = (a, b) -> Long.compare(b.stars, a.stars); break;
            case "Fork 最多": cmp = (a, b) -> Long.compare(b.forks, a.forks); break;
            case "最近更新": cmp = (a, b) -> Long.compare(parseDate(b.pushedAt), parseDate(a.pushedAt)); break;
            case "最新发布": cmp = (a, b) -> Long.compare(parseDate(b.createdAt), parseDate(a.createdAt)); break;
            default: cmp = (a, b) -> Double.compare(b.score, a.score);
        }
        list.sort(cmp);
        return list;
    }

    // ---------------- 数据获取 ----------------
    void refreshPool(boolean manual) {
        if (refreshing) return;
        refreshing = true;
        if (manual) showTab(currentTab);
        new Thread(() -> {
            try {
                String since = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        .format(new Date(System.currentTimeMillis() - 45L * 86400000));
                Map<String, Repo> merged = new LinkedHashMap<>();
                fetchInto(merged, "stars:>15000", "stars", "top");
                fetchInto(merged, "created:>" + since + " stars:>250", "stars", "rising");
                fetchInto(merged, "forks:>2500 stars:>5000", "forks", "forked");
                if (merged.isEmpty()) throw new Exception("empty");
                List<Repo> list = new ArrayList<>(merged.values());
                for (Repo r : list) classify(r);
                savePoolCache(list);
                runOnUiThread(() -> {
                    pool.clear(); pool.addAll(list);
                    updatedAt = System.currentTimeMillis();
                    refreshing = false;
                    showTab(currentTab);
                    toast("✅ 已获取 " + list.size() + " 个热门项目并自动分类");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    refreshing = false;
                    showTab(currentTab);
                    if (manual) toast("获取失败：可能是网络问题或 GitHub 限流，已保留本地数据，稍后再刷新");
                });
            }
        }).start();
    }

    void fetchInto(Map<String, Repo> merged, String q, String sort, String flag) throws Exception {
        String url = "https://api.github.com/search/repositories?q="
                + URLEncoder.encode(q, "UTF-8") + "&sort=" + sort + "&order=desc&per_page=100";
        String body = httpGet(url, "application/vnd.github+json");
        JSONObject o = new JSONObject(body);
        JSONArray items = o.optJSONArray("items");
        if (items == null) return;
        for (int i = 0; i < items.length(); i++) {
            Repo r = Repo.fromJson(items.getJSONObject(i));
            Repo old = merged.get(r.fullName);
            if (old == null) { r.flags.add(flag); merged.put(r.fullName, r); }
            else old.flags.add(flag);
        }
    }

    void doSearch(String keyword) {
        searchHint = "⏳ 正在搜索「" + keyword + "」…";
        searchResults = null;
        showTab("search");
        new Thread(() -> {
            try {
                String q = keyword.startsWith("topic:") ? keyword + " stars:>100"
                        : keyword + " stars:>20";
                String url = "https://api.github.com/search/repositories?q="
                        + URLEncoder.encode(q, "UTF-8") + "&sort=stars&order=desc&per_page=50";
                JSONObject o = new JSONObject(httpGet(url, "application/vnd.github+json"));
                JSONArray items = o.optJSONArray("items");
                List<Repo> list = new ArrayList<>();
                if (items != null) for (int i = 0; i < items.length(); i++) {
                    Repo r = Repo.fromJson(items.getJSONObject(i));
                    classify(r);
                    list.add(r);
                }
                long total = o.optLong("total_count");
                runOnUiThread(() -> {
                    searchResults = list;
                    searchHint = "「" + keyword + "」共找到 " + fmt(total)
                            + " 个项目，下面是人气最高的 " + list.size() + " 个：";
                    showTab("search");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    searchResults = new ArrayList<>();
                    searchHint = "搜索失败：可能是网络问题，或 GitHub 未登录搜索限流（每分钟约 10 次），等一会儿再试。";
                    showTab("search");
                });
            }
        }).start();
    }

    interface ReadmeCb { void done(String text); }

    void loadReadme(Repo r, ReadmeCb cb) {
        new Thread(() -> {
            String cacheName = "readme_" + r.fullName.replace('/', '_') + ".txt";
            File f = new File(getFilesDir(), cacheName);
            String text = null;
            try {
                if (f.exists() && System.currentTimeMillis() - f.lastModified() < 24L * 3600000) {
                    text = readFile(f);
                } else {
                    String raw = httpGet("https://api.github.com/repos/" + r.fullName + "/readme",
                            "application/vnd.github.raw+json");
                    text = cleanMarkdown(raw);
                    writeFile(f, text);
                }
            } catch (Exception ignored) { }
            final String result = text;
            runOnUiThread(() -> cb.done(result));
        }).start();
    }

    String cleanMarkdown(String md) {
        String s = md;
        s = s.replaceAll("(?s)<!--.*?-->", "");
        s = s.replaceAll("!\\[[^\\]]*\\]\\([^)]*\\)", "");            // 图片
        s = s.replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1");          // 链接留文字
        s = s.replaceAll("<[^>]+>", "");                               // HTML 标签
        s = s.replaceAll("(?m)^#{1,6}\\s*", "■ ");                     // 标题
        s = s.replaceAll("\\*\\*([^*]+)\\*\\*", "$1");
        s = s.replaceAll("`{3}[a-zA-Z]*", "———");
        s = s.replaceAll("(?m)^\\|.*\\|$", "");                        // 表格行
        s = s.replaceAll("\\n{3,}", "\n\n").trim();
        if (s.length() > 40000) s = s.substring(0, 40000) + "\n\n…（内容太长，已截断，完整版点「在 GitHub 打开」查看）";
        return s;
    }

    String httpGet(String url, String accept) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("Accept", accept);
        c.setRequestProperty("User-Agent", "GitHubReader-Android");
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        int code = c.getResponseCode();
        InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        return sb.toString();
    }

    // ---------------- 本地存储 ----------------
    void loadPool() {
        pool.clear();
        try {
            File f = new File(getFilesDir(), "pool.json");
            String json = f.exists() ? readFile(f) : null;
            if (json == null || json.isEmpty()) json = Seed.JSON;
            else updatedAt = prefs.getLong("updatedAt", f.lastModified());
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                Repo r = Repo.fromJson(arr.getJSONObject(i));
                classify(r);
                pool.add(r);
            }
        } catch (Exception ignored) { }
    }

    void savePoolCache(List<Repo> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Repo r : list) arr.put(r.toJson());
            writeFile(new File(getFilesDir(), "pool.json"), arr.toString());
            prefs.edit().putLong("updatedAt", System.currentTimeMillis()).apply();
        } catch (Exception ignored) { }
    }

    void loadLocal() {
        try {
            JSONArray fav = new JSONArray(prefs.getString("favorites", "[]"));
            for (int i = 0; i < fav.length(); i++) {
                Repo r = Repo.fromJson(fav.getJSONObject(i));
                classify(r);
                favorites.put(r.fullName, r);
            }
            File tf = new File(getFilesDir(), "trans_cache.json");
            if (tf.exists()) {
                JSONObject tc = new JSONObject(readFile(tf));
                java.util.Iterator<String> keys = tc.keys();
                while (keys.hasNext()) { String k = keys.next(); transCache.put(k, tc.optString(k)); }
            }
            JSONArray his = new JSONArray(prefs.getString("history", "[]"));
            for (int i = 0; i < his.length(); i++) {
                Repo r = Repo.fromJson(his.getJSONObject(i));
                classify(r);
                history.add(r);
            }
        } catch (Exception ignored) { }
    }

    void saveLocal() {
        try {
            JSONArray fav = new JSONArray();
            for (Repo r : favorites.values()) fav.put(r.toJson());
            JSONArray his = new JSONArray();
            for (Repo r : history) his.put(r.toJson());
            prefs.edit().putString("favorites", fav.toString())
                    .putString("history", his.toString()).apply();
        } catch (Exception ignored) { }
    }

    void toggleFav(Repo r) {
        if (favorites.containsKey(r.fullName)) {
            favorites.remove(r.fullName);
            toast("已取消收藏");
        } else {
            favorites.put(r.fullName, r);
            toast("⭐ 已收藏到「收藏」页");
        }
        saveLocal();
    }

    void addHistory(Repo r) {
        history.removeIf(x -> x.fullName.equals(r.fullName));
        history.add(0, r);
        while (history.size() > 30) history.remove(history.size() - 1);
        saveLocal();
    }

    String readFile(File f) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int n;
            while ((n = br.read(buf)) > 0) sb.append(buf, 0, n);
        }
        return sb.toString();
    }

    void writeFile(File f, String s) throws Exception {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(s.getBytes(StandardCharsets.UTF_8));
        }
    }

    // ---------------- 头像 ----------------
    void loadAvatar(Repo r, ImageView iv) {
        if (r.avatar == null || r.avatar.isEmpty()) return;
        Bitmap cached = avatarCache.get(r.avatar);
        if (cached != null) { iv.setImageBitmap(cached); return; }
        String url = r.avatar + (r.avatar.contains("?") ? "&s=96" : "?s=96");
        synchronized (avatarLoading) {
            if (avatarLoading.contains(url)) return;
            avatarLoading.add(url);
        }
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestProperty("User-Agent", "GitHubReader-Android");
                c.setConnectTimeout(10000);
                c.setReadTimeout(10000);
                Bitmap bmp = BitmapFactory.decodeStream(c.getInputStream());
                if (bmp != null) {
                    avatarCache.put(r.avatar, bmp);
                    runOnUiThread(() -> iv.setImageBitmap(bmp));
                }
            } catch (Exception ignored) {
            } finally {
                synchronized (avatarLoading) { avatarLoading.remove(url); }
            }
        }).start();
    }


    // ---------------- AI 翻译与中文介绍 ----------------
    /** 一句话中文介绍：这个项目是干什么的。优先缓存译文，其次本地术语翻译+用途模板。 */
    String purposeLine(Repo r) {
        String cached = transCache.get(r.fullName);
        if (cached != null && !cached.isEmpty()) return "📌 " + cached;
        if (!r.desc.isEmpty() && Translator.chineseRatio(r.desc) > 0.3)
            return "📌 " + r.desc;
        String local = Translator.localTranslate(r.desc);
        if (Translator.chineseRatio(local) >= 0.35 && local.length() >= 6)
            return "📌 " + local;
        // 本地译不完整时，用分类用途 + 中文标签拼出准确的用途介绍
        StringBuilder sb = new StringBuilder("📌 ");
        String cat = r.category.replaceAll("^[^\\u4e00-\\u9fa5]+", "");
        sb.append(cat).append("项目");
        List<String> zhTopics = new ArrayList<>();
        for (String t : r.topics) {
            String zt = Translator.translateTopic(t);
            if (!zt.equals(t) && !zhTopics.contains(zt)) zhTopics.add(zt);
            if (zhTopics.size() >= 3) break;
        }
        if (!zhTopics.isEmpty()) sb.append("，涉及").append(String.join("、", zhTopics));
        if (!local.isEmpty()) sb.append("。").append(local);
        return sb.toString();
    }

    boolean onlineTransEnabled() {
        return !"local".equals(prefs.getString("transMode", "auto"));
    }

    /** 卡片出现时后台翻译简介（限并发、带缓存），译好后刷新该行。 */
    void maybeTranslateDesc(Repo r, TextView target) {
        if (r.desc.isEmpty() || transCache.containsKey(r.fullName)) return;
        if (Translator.chineseRatio(r.desc) > 0.3) return;
        if (!onlineTransEnabled()) return;
        synchronized (translating) {
            if (translating.contains(r.fullName) || activeTrans >= 3) return;
            translating.add(r.fullName);
            activeTrans++;
        }
        Translator.translateOnline(r.desc,
                prefs.getString("aiBase", ""), prefs.getString("aiKey", ""),
                prefs.getString("aiModel", ""), zh -> {
                    synchronized (translating) {
                        translating.remove(r.fullName);
                        activeTrans--;
                    }
                    if (zh != null && !zh.isEmpty()) {
                        transCache.put(r.fullName, zh);
                        saveTransCache();
                        runOnUiThread(() -> {
                            if (r.fullName.equals(target.getTag())
                                    || target.getTag() == null)
                                target.setText("📌 " + zh);
                        });
                    }
                });
    }

    void translateDescNow(Repo r, Translator.Callback cb) {
        Translator.translateOnline(r.desc,
                prefs.getString("aiBase", ""), prefs.getString("aiKey", ""),
                prefs.getString("aiModel", ""), zh -> {
                    if (zh != null && !zh.isEmpty()) {
                        transCache.put(r.fullName, zh);
                        saveTransCache();
                    }
                    runOnUiThread(() -> cb.done(zh));
                });
    }

    interface LongTransCb { void progress(int done, int total, String textSoFar); }

    /** 长文（README）分段翻译，逐段回调进度；单段失败保留原文。 */
    void translateLongText(String text, LongTransCb cb) {
        new Thread(() -> {
            List<String> chunks = new ArrayList<>();
            StringBuilder cur = new StringBuilder();
            for (String para : text.split("\n")) {
                if (cur.length() + para.length() > 1200 && cur.length() > 0) {
                    chunks.add(cur.toString());
                    cur = new StringBuilder();
                }
                cur.append(para).append("\n");
                if (chunks.size() >= 12) break;
            }
            if (cur.length() > 0 && chunks.size() < 12) chunks.add(cur.toString());
            StringBuilder result = new StringBuilder();
            for (int i = 0; i < chunks.size(); i++) {
                String chunk = chunks.get(i);
                String zh = null;
                if (Translator.chineseRatio(chunk) > 0.3) zh = chunk;
                else {
                    String key = prefs.getString("aiKey", "");
                    if (!key.isEmpty()) zh = Translator.translateWithAi(chunk,
                            prefs.getString("aiBase", ""), key,
                            prefs.getString("aiModel", ""));
                    if (zh == null) zh = Translator.translateGoogle(chunk);
                    if (zh == null) zh = Translator.translateMyMemory(chunk);
                    if (zh == null) zh = Translator.localTranslate(chunk);
                }
                result.append(zh).append("\n");
                final int done = i + 1;
                final String snapshot = result.toString();
                runOnUiThread(() -> cb.progress(done, chunks.size(), snapshot));
            }
            if (text.length() > 15000) {
                final String tail = result + "\n（原文较长，只翻译了前一部分，完整版点「在 GitHub 打开」）";
                runOnUiThread(() -> cb.progress(chunks.size(), chunks.size(), tail));
            }
        }).start();
    }

    void saveTransCache() {
        try {
            JSONObject o = new JSONObject();
            for (Map.Entry<String, String> e : transCache.entrySet())
                o.put(e.getKey(), e.getValue());
            writeFile(new File(getFilesDir(), "trans_cache.json"), o.toString());
        } catch (Exception ignored) { }
    }

    // ---------------- 设置页 ----------------
    View settingsPage() {
        LinearLayout page = new LinearLayout(this);
        page.addView(tv("⚙️ 设置", 22, TEXT, true));

        page.addView(sectionTitle("🤖 AI 翻译引擎"));
        TextView tHint = tv("每个项目下面都会有中文介绍。自动模式：先用内置编程术语词库立刻显示，"
                + "再在后台用在线神经翻译把简介译准并缓存；填了自己的 AI API 后优先用大模型翻译。",
                13, SUB, false);
        tHint.setLineSpacing(0, 1.3f);
        page.addView(tHint);
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(10), 0, 0);
        String[][] modes = {{"auto", "自动翻译"}, {"local", "仅本地词库"}};
        for (String[] m : modes) {
            boolean sel = m[0].equals(prefs.getString("transMode", "auto"));
            TextView c = chip((sel ? "● " : "○ ") + m[1], sel ? ACCENT : CARD, sel ? TEXT : SUB);
            c.setOnClickListener(v -> {
                prefs.edit().putString("transMode", m[0]).apply();
                showTab("settings");
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.rightMargin = dp(8);
            modeRow.addView(c, cp);
        }
        page.addView(modeRow);

        page.addView(sectionTitle("🧠 自备 AI 大模型 API（可选，更高端）"));
        TextView aiHint = tv("支持 OpenAI 兼容接口（OpenAI / DeepSeek / 通义 / Kimi / 本地 Ollama 等）。"
                + "密钥只保存在你手机本地，不会上传到别处。留空则用免费在线翻译。",
                13, SUB, false);
        aiHint.setLineSpacing(0, 1.3f);
        page.addView(aiHint);
        EditText baseIn = settingInput("接口地址，如 https://api.deepseek.com/v1",
                prefs.getString("aiBase", ""));
        EditText keyIn = settingInput("API 密钥（sk-…）", prefs.getString("aiKey", ""));
        EditText modelIn = settingInput("模型名，如 deepseek-chat / gpt-4o-mini",
                prefs.getString("aiModel", ""));
        page.addView(baseIn); page.addView(keyIn); page.addView(modelIn);
        LinearLayout aiRow = new LinearLayout(this);
        aiRow.setOrientation(LinearLayout.HORIZONTAL);
        aiRow.setPadding(0, dp(10), 0, 0);
        TextView saveBtn = chip("💾 保存 AI 设置", ACCENT, TEXT);
        saveBtn.setOnClickListener(v -> {
            prefs.edit()
                    .putString("aiBase", baseIn.getText().toString().trim())
                    .putString("aiKey", keyIn.getText().toString().trim())
                    .putString("aiModel", modelIn.getText().toString().trim())
                    .apply();
            toast("✅ 已保存，之后翻译优先用你的 AI 模型");
        });
        aiRow.addView(saveBtn);
        TextView testBtn = chip("🧪 测试翻译", CARD, TEXT);
        LinearLayout.LayoutParams tbp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbp2.leftMargin = dp(8);
        testBtn.setOnClickListener(v -> {
            testBtn.setText("⏳ 测试中…");
            Translator.translateOnline(
                    "A lightweight framework for building AI agents with tool calling.",
                    baseIn.getText().toString().trim(), keyIn.getText().toString().trim(),
                    modelIn.getText().toString().trim(), zh -> runOnUiThread(() -> {
                        testBtn.setText("🧪 测试翻译");
                        toast(zh != null ? "译文：" + zh : "翻译失败：检查网络/代理或 AI 设置");
                    }));
        });
        aiRow.addView(testBtn, tbp2);
        page.addView(aiRow);

        page.addView(sectionTitle("🗂️ 分类说明（共 16 类）"));
        for (Map.Entry<String, String> e : CAT_DESC.entrySet()) {
            TextView line = tv(e.getKey() + " — " + e.getValue(), 13, SUB, false);
            line.setPadding(dp(2), dp(4), dp(2), dp(4));
            page.addView(line);
        }
        TextView catNote = tv("分类依据：项目标签（权重最高）> 项目名 > 简介关键词 > 编程语言；"
                + "清单/教程类统一归学习资源；同时符合两类的项目会显示主分类 + 次分类。",
                12, GOLD, false);
        catNote.setPadding(dp(2), dp(8), dp(2), 0);
        catNote.setLineSpacing(0, 1.3f);
        page.addView(catNote);

        page.addView(sectionTitle("🧹 数据"));
        TextView clearBtn = chip("清除翻译缓存（已缓存 " + transCache.size() + " 条）", CARD, TEXT);
        clearBtn.setOnClickListener(v -> {
            transCache.clear();
            saveTransCache();
            toast("翻译缓存已清除");
            showTab("settings");
        });
        page.addView(clearBtn);
        TextView about = tv("GitHub 优选 v1.1 · 数据来自 GitHub 官方公开接口 · "
                + "翻译由内置术语词库 + 在线神经翻译 + 可选自备 AI 模型完成", 12, SUB, false);
        about.setPadding(dp(2), dp(16), dp(2), 0);
        about.setLineSpacing(0, 1.3f);
        page.addView(about);
        return scrollPage(page);
    }

    EditText settingInput(String hint, String value) {
        EditText in = new EditText(this);
        in.setHint(hint);
        in.setHintTextColor(SUB);
        in.setText(value);
        in.setTextColor(TEXT);
        in.setTextSize(14);
        in.setSingleLine(true);
        in.setBackground(round(CARD, 12));
        in.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        in.setLayoutParams(lp);
        return in;
    }

    // ---------------- 小工具 ----------------
    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    TextView tv(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    TextView chip(String s, int bg, int fg) {
        TextView t = tv(s, 13, fg, false);
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        t.setBackground(round(bg, 20));
        return t;
    }

    TextView sectionTitle(String s) {
        TextView t = tv(s, 17, TEXT, true);
        t.setPadding(dp(2), dp(18), dp(2), dp(10));
        return t;
    }

    TextView emptyHint(String s) {
        TextView t = tv(s, 14, SUB, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(24), dp(16), dp(24));
        t.setBackground(round(CARD, 14));
        return t;
    }

    TextView loadMoreBtn(Runnable action) {
        TextView b = tv("加载更多 ↓", 14, ACCENT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(12), dp(14), dp(12), dp(14));
        b.setBackground(round(CARD, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    TextView footNote() {
        TextView t = tv("数据来自 GitHub 官方公开接口 · 未登录时接口有频率限制，App 已做本地缓存\n"
                + "分类与推荐分由 App 根据项目标签、Star/Fork 人气、更新活跃度自动计算", 11, SUB, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(20), dp(8), dp(4));
        return t;
    }

    void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { toast("打不开这个链接"); }
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    String fmt(long n) {
        if (n >= 10000) {
            double w = n / 10000.0;
            return (w >= 100 ? String.format(Locale.US, "%.0f", w)
                    : String.format(Locale.US, "%.1f", w)) + "万";
        }
        return String.valueOf(n);
    }

    long parseDate(String iso) {
        if (iso == null || iso.isEmpty()) return 0;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = f.parse(iso);
            return d != null ? d.getTime() : 0;
        } catch (Exception e) { return 0; }
    }

    String dateStr(long ms) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date(ms));
    }

    String relTime(long ms) {
        long diff = System.currentTimeMillis() - ms;
        if (diff < 0) return "刚刚";
        long min = diff / 60000;
        if (min < 1) return "刚刚";
        if (min < 60) return min + "分钟前";
        long h = min / 60;
        if (h < 24) return h + "小时前";
        long d = h / 24;
        if (d < 30) return d + "天前";
        long mo = d / 30;
        if (mo < 12) return mo + "个月前";
        return (mo / 12) + "年前";
    }
}
