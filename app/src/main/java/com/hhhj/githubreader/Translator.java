package com.hhhj.githubreader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 内置翻译引擎（三层）：
 * 1) 本地编程术语词库（400+ 术语/短语）——离线可用，专为 GitHub 项目简介优化；
 * 2) 在线神经机器翻译（免密钥接口，自动切换）——整句准确翻译；
 * 3) 用户自备的 AI 大模型 API（OpenAI 兼容接口，可选）——翻译 + 项目讲解。
 * 结果全部本地缓存，同一个项目只翻译一次。
 */
class Translator {

    // ---------------- 编程术语词库 ----------------
    static final Map<String, String> GLOSSARY = new HashMap<>();
    static {
        String[][] pairs = {
            // 通用项目用语
            {"open source","开源"},{"open-source","开源"},{"free and open source","免费开源"},
            {"self hosted","自托管"},{"self-hosted","自托管"},{"self hostable","可自托管"},
            {"lightweight","轻量级"},{"blazing fast","极速"},{"high performance","高性能"},
            {"easy to use","易于使用"},{"user friendly","对用户友好"},{"cross platform","跨平台"},
            {"real time","实时"},{"real-time","实时"},{"out of the box","开箱即用"},
            {"batteries included","功能齐全"},{"production ready","可用于生产环境"},
            {"framework","框架"},{"library","库"},{"toolkit","工具包"},{"toolbox","工具箱"},
            {"platform","平台"},{"application","应用"},{"app","应用"},{"client","客户端"},
            {"server","服务器"},{"database","数据库"},{"editor","编辑器"},{"player","播放器"},
            {"downloader","下载器"},{"converter","转换器"},{"generator","生成器"},
            {"manager","管理器"},{"automation","自动化"},{"monitoring","监控"},
            {"dashboard","仪表盘"},{"interface","界面"},{"user interface","用户界面"},
            {"command line","命令行"},{"cli","命令行工具"},{"terminal","终端"},
            {"browser","浏览器"},{"extension","扩展"},{"plugin","插件"},{"theme","主题"},
            {"template","模板"},{"boilerplate","脚手架模板"},{"starter","起步模板"},
            {"component","组件"},{"components","组件"},{"widget","小部件"},
            {"collection","合集"},{"curated list","精选清单"},{"curated","精选"},
            {"awesome list","精选清单"},{"list of","清单："},{"resources","资源"},
            {"tutorial","教程"},{"tutorials","教程"},{"guide","指南"},{"handbook","手册"},
            {"cheatsheet","速查表"},{"roadmap","学习路线图"},{"examples","示例"},
            {"example","示例"},{"learn","学习"},{"learning","学习"},{"course","课程"},
            {"book","书籍"},{"books","书籍"},{"interview","面试"},{"algorithm","算法"},
            {"algorithms","算法"},{"data structures","数据结构"},{"from scratch","从零开始"},
            {"build your own","自己动手实现"},{"master","掌握"},{"programming","编程"},
            {"developer","开发者"},{"developers","开发者"},{"development","开发"},
            {"software","软件"},{"hardware","硬件"},{"code","代码"},{"coding","编程"},
            {"build","构建"},{"create","创建"},{"manage","管理"},{"management","管理"},
            {"modern","现代"},{"simple","简单"},{"powerful","强大"},{"beautiful","美观"},
            {"fast","快速"},{"free","免费"},{"alternative to","替代品："},{"alternative","替代方案"},
            {"clone of","仿制版："},{"powered by","基于"},{"based on","基于"},
            {"written in","使用…编写"},{"support for","支持"},{"supports","支持"},
            {"support","支持"},{"feature","功能"},{"features","功能"},{"tool","工具"},
            {"tools","工具"},{"utility","实用工具"},{"utilities","实用工具"},
            {"productivity","生产力"},{"workflow","工作流"},{"api","接口"},
            {"sdk","开发包"},{"documentation","文档"},{"docs","文档"},
            {"official","官方"},{"community","社区"},{"project","项目"},
            {"system","系统"},{"network","网络"},{"security","安全"},{"privacy","隐私"},
            {"password","密码"},{"encryption","加密"},{"proxy","代理"},{"vpn","VPN代理"},
            {"download","下载"},{"upload","上传"},{"file","文件"},{"files","文件"},
            {"image","图片"},{"images","图片"},{"video","视频"},{"audio","音频"},
            {"music","音乐"},{"photo","照片"},{"design","设计"},{"font","字体"},
            {"icon","图标"},{"icons","图标"},{"color","颜色"},{"animation","动画"},
            {"game","游戏"},{"games","游戏"},{"engine","引擎"},{"emulator","模拟器"},
            {"operating system","操作系统"},{"linux","Linux"},{"windows","Windows"},
            {"macos","macOS"},{"android","安卓"},{"ios","iOS"},{"mobile","移动端"},
            {"web","网页"},{"website","网站"},{"frontend","前端"},{"front end","前端"},
            {"backend","后端"},{"back end","后端"},{"full stack","全栈"},{"fullstack","全栈"},
            {"cloud","云端"},{"desktop","桌面端"},{"native","原生"},
            // AI / 数据
            {"artificial intelligence","人工智能"},{"machine learning","机器学习"},
            {"deep learning","深度学习"},{"neural network","神经网络"},
            {"large language model","大语言模型"},{"language model","语言模型"},
            {"llm","大模型"},{"llms","大模型"},{"gpt","GPT"},{"chatbot","聊天机器人"},
            {"ai agent","AI智能体"},{"ai agents","AI智能体"},{"agent","智能体"},
            {"agents","智能体"},{"agentic","智能体化的"},{"generative ai","生成式AI"},
            {"computer vision","计算机视觉"},{"natural language processing","自然语言处理"},
            {"nlp","自然语言处理"},{"speech recognition","语音识别"},
            {"text to speech","文字转语音"},{"image generation","图像生成"},
            {"stable diffusion","Stable Diffusion图像生成"},{"diffusion","扩散模型"},
            {"transformer","Transformer模型"},{"fine tuning","微调"},{"fine-tuning","微调"},
            {"inference","推理"},{"training","训练"},{"dataset","数据集"},
            {"data science","数据科学"},{"data analysis","数据分析"},{"analytics","数据分析"},
            {"recommendation system","推荐系统"},{"object detection","目标检测"},
            {"face recognition","人脸识别"},{"ocr","文字识别"},{"embedding","向量嵌入"},
            {"embeddings","向量嵌入"},{"vector database","向量数据库"},
            {"rag","检索增强生成"},{"prompt","提示词"},{"prompts","提示词"},
            {"model","模型"},{"models","模型"},{"openai","OpenAI"},{"chatgpt","ChatGPT"},
            {"claude","Claude"},{"gemini","Gemini"},{"deepseek","DeepSeek"},
            {"ollama","Ollama"},{"hugging face","Hugging Face"},{"pytorch","PyTorch"},
            {"tensorflow","TensorFlow"},{"automation agent","自动化智能体"},
            {"voice","语音"},{"speech","语音"},{"translation","翻译"},{"translate","翻译"},
            // 开发技术
            {"javascript","JavaScript"},{"typescript","TypeScript"},{"python","Python"},
            {"java","Java"},{"golang","Go语言"},{"rust","Rust"},{"kotlin","Kotlin"},
            {"swift","Swift"},{"php","PHP"},{"ruby","Ruby"},{"react","React"},
            {"vue","Vue"},{"angular","Angular"},{"node js","Node.js"},{"nodejs","Node.js"},
            {"docker","Docker容器"},{"kubernetes","Kubernetes"},{"git","Git"},
            {"github","GitHub"},{"sql","SQL"},{"nosql","NoSQL"},{"redis","Redis"},
            {"mysql","MySQL"},{"postgresql","PostgreSQL"},{"mongodb","MongoDB"},
            {"sqlite","SQLite"},{"graphql","GraphQL"},{"rest api","REST接口"},
            {"websocket","WebSocket"},{"microservices","微服务"},{"orm","ORM映射"},
            {"authentication","身份认证"},{"authorization","权限控制"},
            {"crawler","爬虫"},{"scraper","抓取工具"},{"web scraping","网页抓取"},
            {"testing","测试"},{"debug","调试"},{"debugging","调试"},{"compiler","编译器"},
            {"runtime","运行时"},{"virtual machine","虚拟机"},{"kernel","内核"},
            {"deployment","部署"},{"deploy","部署"},{"devops","运维"},
            {"ci cd","持续集成/部署"},{"monitoring tool","监控工具"},
            {"log","日志"},{"logs","日志"},{"backup","备份"},{"sync","同步"},
            {"search engine","搜索引擎"},{"full text search","全文搜索"},
            {"static site","静态网站"},{"blog","博客"},{"cms","内容管理系统"},
            {"e commerce","电子商务"},{"payment","支付"},{"chat","聊天"},
            {"messaging","消息"},{"email","邮件"},{"calendar","日历"},{"notes","笔记"},
            {"note taking","记笔记"},{"todo","待办事项"},{"task management","任务管理"},
            {"office","办公"},{"pdf","PDF"},{"ebook","电子书"},{"rss","RSS订阅"},
            {"reader","阅读器"},{"markdown","Markdown"},{"office documents","办公文档"},
            {"convert","转换"},{"converting","转换"},{"extraction","提取"},
            {"blockchain","区块链"},{"bitcoin","比特币"},{"ethereum","以太坊"},
            {"web3","Web3"},{"smart contract","智能合约"},{"cryptocurrency","加密货币"},
            {"trading","交易"},{"finance","金融"},{"stock","股票"},
            {"iot","物联网"},{"embedded","嵌入式"},{"raspberry pi","树莓派"},
            {"home automation","智能家居"},{"smart home","智能家居"},
            {"media server","媒体服务器"},{"streaming","流媒体"},{"torrent","种子下载"},
            {"file sharing","文件共享"},{"file manager","文件管理器"},
            {"screenshot","截图"},{"screen recording","录屏"},{"wallpaper","壁纸"},
            {"clipboard","剪贴板"},{"launcher","启动器"},{"keyboard","键盘"},
            {"password manager","密码管理器"},{"ad blocker","广告拦截"},
            {"adblock","广告拦截"},{"firewall","防火墙"},{"antivirus","杀毒软件"},
            {"vulnerability","漏洞"},{"penetration testing","渗透测试"},
            {"hacking","黑客技术"},{"forensics","取证"},{"malware","恶意软件"},
            {"reverse engineering","逆向工程"},{"decompiler","反编译器"},
            {"activator","激活工具"},{"crack","破解"},{"license","许可证"},
            {"your favorite","你喜欢的"},{"favorite","喜欢的"},{"technologies","技术"},
            {"technology","技术"},{"recreating","重新实现"},{"recreate","重新实现"},
            {"everything","一切"},{"anything","任何东西"},{"anyone","任何人"},
            {"everyone","所有人"},{"world","世界"},{"daily","每日"},{"weekly","每周"},
            {"personal","个人的"},{"private","私密的"},{"secure","安全的"},
            {"anonymous","匿名的"},{"decentralized","去中心化的"},
            {"peer to peer","点对点"},{"p2p","点对点"},
            {"all in one","一体化"},{"one click","一键"},{"no code","零代码"},
            {"low code","低代码"},{"drag and drop","拖拽式"},
            {"visual","可视化"},{"interactive","交互式"},{"responsive","响应式"},
            {"customizable","可定制"},{"configurable","可配置"},{"extensible","可扩展"},
            {"modular","模块化"},{"scalable","可扩展"},{"reliable","可靠"},
            {"efficient","高效"},{"minimal","极简"},{"minimalist","极简主义"},
            {"elegant","优雅"},{"delightful","令人愉悦"},{"amazing","出色"},
            {"ultimate","终极"},{"complete","完整"},{"comprehensive","全面"},
            {"advanced","高级"},{"professional","专业"},{"enterprise","企业级"},
            {"for beginners","适合初学者"},{"beginner friendly","对新手友好"},
            {"step by step","一步步"},{"hands on","动手实践"},
            {"interview preparation","面试准备"},{"coding challenge","编程挑战"},
            {"system design","系统设计"},{"computer science","计算机科学"},
            {"public apis","公共接口"},{"public api","公共接口"},
            {"apis","接口"},{"api list","接口清单"},
            {"domain","域名"},{"dns","DNS"},{"free domain","免费域名"},
            {"registration","注册"},{"hosting","托管"},{"serverless","无服务器"},
            {"analytics tool","分析工具"},{"visualization","可视化"},
            {"charts","图表"},{"chart","图表"},{"graph","图表"},{"diagram","流程图"},
            {"whiteboard","白板"},{"drawing","绘图"},{"painting","绘画"},
            {"3d","3D"},{"rendering","渲染"},{"modeling","建模"},
            {"video editor","视频编辑器"},{"image editor","图片编辑器"},
            {"audio editor","音频编辑器"},{"music player","音乐播放器"},
            {"video player","视频播放器"},{"photo manager","照片管理"},
            {"social media","社交媒体"},{"social network","社交网络"},
            {"forum","论坛"},{"wiki","维基"},{"knowledge base","知识库"},
            {"bookmark","书签"},{"bookmarks","书签"},{"history","历史记录"},
            {"tab management","标签页管理"},{"new tab","新标签页"},
            {"dark mode","深色模式"},{"light theme","浅色主题"},
            {"notification","通知"},{"notifications","通知"},
            {"reminder","提醒"},{"timer","计时器"},{"clock","时钟"},
            {"weather","天气"},{"news","新闻"},{"map","地图"},{"maps","地图"},
            {"location","定位"},{"gps","GPS定位"},{"travel","旅行"},
            {"shopping","购物"},{"store","商店"},{"shop","商店"},
            {"health","健康"},{"fitness","健身"},{"medical","医疗"},
            {"education","教育"},{"student","学生"},{"teacher","教师"},
            {"children","儿童"},{"kids","儿童"},{"family","家庭"},
            {"recipe","食谱"},{"food","美食"},{"cooking","烹饪"},
            {"book reader","电子书阅读器"},{"comic","漫画"},{"manga","漫画"},
            {"anime","动漫"},{"movie","电影"},{"movies","电影"},{"tv","电视"},
            {"podcast","播客"},{"radio","电台"},{"live streaming","直播"},
            {"screen sharing","屏幕共享"},{"remote desktop","远程桌面"},
            {"remote control","远程控制"},{"file transfer","文件传输"},
            {"cloud storage","云存储"},{"object storage","对象存储"},
            {"message queue","消息队列"},{"task queue","任务队列"},
            {"workflow automation","流程自动化"},{"webhook","Webhook回调"},
            {"integration","集成"},{"integrations","集成"},{"connector","连接器"},
            {"data pipeline","数据管道"},{"etl","数据抽取转换"},
            {"big data","大数据"},{"real time data","实时数据"},
            {"time series","时间序列"},{"geospatial","地理空间"},
            {"scientific computing","科学计算"},{"mathematics","数学"},
            {"physics","物理"},{"chemistry","化学"},{"biology","生物"},
            {"bioinformatics","生物信息学"},{"genomics","基因组学"},
            {"robotics","机器人"},{"drone","无人机"},{"autonomous","自动驾驶"},
            {"self driving","自动驾驶"},{"computer","电脑"},{"hardware hacking","硬件破解"},
            {"firmware","固件"},{"bootloader","引导程序"},{"driver","驱动"},
            {"drivers","驱动"},{"usb","USB"},{"bluetooth","蓝牙"},{"wifi","WiFi"},
            {"networking","组网"},{"network tools","网络工具"},
            {"port scanner","端口扫描"},{"packet","数据包"},{"protocol","协议"},
            {"http client","HTTP客户端"},{"http server","HTTP服务器"},
            {"reverse proxy","反向代理"},{"load balancer","负载均衡"},
            {"cache","缓存"},{"caching","缓存"},{"cdn","CDN加速"},
            {"ssl","SSL证书"},{"tls","TLS加密"},{"certificate","证书"},
            {"oauth","OAuth授权"},{"jwt","JWT令牌"},{"session","会话"},
            {"cookie","Cookie"},{"cookies","Cookie"},
            {"form","表单"},{"forms","表单"},{"validation","校验"},
            {"routing","路由"},{"router","路由器"},{"state management","状态管理"},
            {"server side rendering","服务端渲染"},{"ssr","服务端渲染"},
            {"static generation","静态生成"},{"hydration","水合渲染"},
            {"bundler","打包工具"},{"build tool","构建工具"},
            {"package manager","包管理器"},{"dependency","依赖"},
            {"dependencies","依赖"},{"version control","版本控制"},
            {"code editor","代码编辑器"},{"ide","集成开发环境"},
            {"text editor","文本编辑器"},{"syntax highlighting","语法高亮"},
            {"autocomplete","自动补全"},{"linting","代码检查"},{"formatter","代码格式化"},
            {"code review","代码审查"},{"continuous integration","持续集成"},
            {"infrastructure as code","基础设施即代码"},
            {"configuration","配置"},{"config","配置"},{"settings","设置"},
            {"environment","环境"},{"sandbox","沙盒"},{"playground","在线演练场"},
            {"benchmark","性能基准"},{"performance","性能"},{"optimization","优化"},
            {"profiling","性能分析"},{"memory","内存"},{"cpu","CPU"},
            {"gpu","GPU显卡"},{"parallel","并行"},{"concurrency","并发"},
            {"async","异步"},{"asynchronous","异步"},{"thread","线程"},
            {"event driven","事件驱动"},{"reactive","响应式编程"},
            {"functional programming","函数式编程"},{"object oriented","面向对象"},
            {"design pattern","设计模式"},{"design patterns","设计模式"},
            {"best practices","最佳实践"},{"clean code","整洁代码"},
            {"refactoring","重构"},{"legacy","遗留系统"},{"migration","迁移"},
            {"upgrade","升级"},{"update","更新"},{"release","发布版本"},
            {"changelog","更新日志"},{"roadmap to","路线图："},{"path to","通往…之路"},
            {"getting started","快速入门"},{"quick start","快速开始"},
            {"installation","安装"},{"install","安装"},{"setup","安装配置"},
            {"usage","使用方法"},{"examples and","示例与"},{"demo","演示"},
            {"showcase","作品展示"},{"gallery","画廊"},{"portfolio","作品集"},
            {"resume","简历"},{"cv","简历"},{"job","工作"},{"career","职业"},
            {"freelance","自由职业"},{"startup","创业公司"},{"business","商业"},
            {"marketing","营销"},{"seo","搜索引擎优化"},{"advertising","广告"},
            {"customer","客户"},{"crm","客户关系管理"},{"erp","企业资源规划"},
            {"inventory","库存"},{"accounting","会计"},{"invoice","发票"},
            {"billing","计费"},{"subscription","订阅"},{"membership","会员"},
            {"donation","捐赠"},{"sponsor","赞助"},{"support us","支持我们"},
            {"contributors","贡献者"},{"contributing","参与贡献"},
            {"maintained","维护"},{"actively maintained","持续维护中"},
            {"community driven","社区驱动"},{"volunteer","志愿者"},
            {"nonprofit","非营利"},{"charity","慈善"},
            {"for","用于"},{"with","带"},{"and","和"},{"of","的"},{"to","到"},
            {"by","通过"},{"in","在"},{"on","在"},{"your","你的"},{"you","你"},
            {"a",""},{"an",""},{"the",""},{"this","这个"},{"that","那个"},
            {"building","构建"},{"creating","创建"},{"managing","管理"},
            {"converting","转换"},{"calling","调用"},{"memory","记忆"},
            {"end to end","端到端"},{"awesome","精选"},{"using","使用"},
            {"use","使用"},{"used","使用"},{"make","制作"},{"making","制作"},
            {"get","获取"},{"getting","获取"},{"run","运行"},{"running","运行"},
            {"start","开始"},{"starting","开始"},{"help","帮助"},{"helps","帮助"},
            {"allows","允许"},{"allow","允许"},{"enables","实现"},{"enable","实现"},
            {"provides","提供"},{"provide","提供"},{"includes","包含"},
            {"include","包含"},{"including","包括"},{"based","基于"},
            {"designed","专为"},{"built","构建"},{"written","编写"},
            {"simple and","简单且"},{"fast and","快速且"},{"easy","简单"},
            {"easily","轻松"},{"quickly","快速"},{"directly","直接"},
            {"automatically","自动"},{"manually","手动"},{"locally","在本地"},
            {"local","本地"},{"remote","远程"},{"online","在线"},
            {"offline","离线"},{"free software","自由软件"},
            {"source code","源代码"},{"codebase","代码库"},
            {"repository","仓库"},{"repo","仓库"},{"commit","提交"},
            {"issue","议题"},{"issues","议题"},{"pull request","拉取请求"},
            {"branch","分支"},{"merge","合并"},{"fork","派生"},
            {"star","星标"},{"watch","关注"},{"follow","关注"},
            {"release notes","发布说明"},{"changelog","更新日志"},
            {"getting started guide","入门指南"},{"quickstart","快速入门"},
            {"step by step guide","分步指南"},{"in depth","深入"},
            {"deep dive","深入解析"},{"under the hood","底层原理"},
            {"best practice","最佳实践"},{"real world","真实场景"},
            {"production","生产环境"},{"development environment","开发环境"},
            {"user experience","用户体验"},{"developer experience","开发者体验"},
            {"command line interface","命令行界面"},{"graphical user interface","图形界面"},
            {"gui","图形界面"},{"tui","终端界面"},{"api client","接口客户端"},
            {"http","HTTP"},{"https","HTTPS"},{"json","JSON"},{"xml","XML"},
            {"yaml","YAML"},{"toml","TOML"},{"csv","CSV"},{"sql database","SQL数据库"},
            {"key value","键值"},{"in memory","内存中"},{"on device","在设备上"},
            {"edge computing","边缘计算"},{"internet of things","物联网"},
            {"augmented reality","增强现实"},{"virtual reality","虚拟现实"},
            {"mixed reality","混合现实"},{"3d printing","3D打印"},
            {"computer graphics","计算机图形学"},{"game development","游戏开发"},
            {"web development","网页开发"},{"app development","应用开发"},
            {"software development","软件开发"},{"mobile development","移动开发"},
            {"frontend development","前端开发"},{"backend development","后端开发"},
            {"full stack development","全栈开发"},{"data engineering","数据工程"},
            {"machine learning model","机器学习模型"},{"ai model","AI模型"},
            {"language models","语言模型"},{"foundation model","基础模型"},
            {"multimodal","多模态"},{"vision language","视觉语言"},
            {"text to image","文字生成图片"},{"text to video","文字生成视频"},
            {"image to text","图片转文字"},{"voice cloning","声音克隆"},
            {"face swap","换脸"},{"background removal","去除背景"},
            {"upscaling","超分辨率放大"},{"super resolution","超分辨率"},
            {"code generation","代码生成"},{"code completion","代码补全"},
            {"pair programming","结对编程"},{"vibe coding","氛围编程"},
        };
        for (String[] p : pairs) GLOSSARY.put(normalize(p[0]), p[1]);
    }

    static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replace('-', ' ').replace('_', ' ')
                .replaceAll("\\s+", " ").trim();
    }

    /** 本地术语翻译：贪心最长短语匹配，未知词保留原文（专有名词不乱译）。 */
    static String localTranslate(String text) {
        if (text == null || text.trim().isEmpty()) return "";
        if (chineseRatio(text) > 0.3) return text.trim();
        String cleaned = text.replaceAll("https?://\\S+", " ")
                .replaceAll("[\\uD800-\\uDFFF]", " ")
                .replaceAll("[:][a-z_]+[:]", " ");
        String[] tokens = cleaned.split("\\s+");
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < tokens.length) {
            String best = null;
            int bestLen = 0;
            for (int len = Math.min(4, tokens.length - i); len >= 1; len--) {
                StringBuilder phrase = new StringBuilder();
                for (int j = 0; j < len; j++) {
                    if (j > 0) phrase.append(' ');
                    phrase.append(stripPunct(tokens[i + j]));
                }
                String hit = GLOSSARY.get(normalize(phrase.toString()));
                if (hit == null && len == 1) {
                    String w = normalize(phrase.toString());
                    if (w.endsWith("ies") && w.length() > 3)
                        hit = GLOSSARY.get(w.substring(0, w.length() - 3) + "y");
                    else if (w.endsWith("es") && w.length() > 2)
                        hit = GLOSSARY.get(w.substring(0, w.length() - 2));
                    if (hit == null && w.endsWith("s") && w.length() > 1)
                        hit = GLOSSARY.get(w.substring(0, w.length() - 1));
                }
                if (hit != null) { best = hit; bestLen = len; break; }
            }
            if (best != null) {
                out.add(best);
                // 保留原短语末尾的标点
                String last = tokens[i + bestLen - 1];
                if (last.endsWith(".") || last.endsWith("。")) out.add("。");
                else if (last.endsWith(",")) out.add("，");
                i += bestLen;
            } else {
                String w = tokens[i];
                if (!w.isEmpty()) out.add(w);
                i++;
            }
        }
        String s = String.join("", out);
        s = s.replaceAll("([\\u4e00-\\u9fa5])\\s+", "$1")
             .replaceAll("\\s+([\\u4e00-\\u9fa5])", "$1")
             .replaceAll("。+", "。").replaceAll("^[,，。：:\\s]+", "")
             .replaceAll("\\s+", " ").trim();
        return s;
    }

    static String stripPunct(String w) {
        return w.replaceAll("^[^A-Za-z0-9+#]+|[^A-Za-z0-9+#]+$", "");
    }

    static double chineseRatio(String s) {
        if (s == null || s.isEmpty()) return 0;
        int zh = 0, total = 0;
        for (char c : s.toCharArray()) {
            if (c >= '\u4e00' && c <= '\u9fa5') { zh++; total++; }
            else if (Character.isLetter(c)) total++;
        }
        return total == 0 ? 0 : (double) zh / total;
    }

    /** 翻译单个标签/主题词，如 machine-learning -> 机器学习。 */
    static String translateTopic(String topic) {
        String hit = GLOSSARY.get(normalize(topic));
        return hit != null ? hit : topic;
    }

    // ---------------- 在线翻译 ----------------
    interface Callback { void done(String translated); }

    /**
     * 在线整句翻译：优先用户自备 AI API，其次免密钥神经翻译接口（两个互备）。
     * 全部失败时回调 null，调用方回退到本地术语翻译。
     */
    static void translateOnline(String text, String aiBase, String aiKey, String aiModel,
                                Callback cb) {
        new Thread(() -> {
            String result = null;
            if (aiKey != null && !aiKey.trim().isEmpty()) {
                result = translateWithAi(text, aiBase, aiKey, aiModel);
            }
            if (result == null) result = translateGoogle(text);
            if (result == null) result = translateMyMemory(text);
            cb.done(result);
        }).start();
    }

    static String translateGoogle(String text) {
        try {
            String url = "https://translate.googleapis.com/translate_a/single"
                    + "?client=gtx&sl=auto&tl=zh-CN&dt=t&q="
                    + URLEncoder.encode(text, "UTF-8");
            String body = httpGet(url);
            JSONArray root = new JSONArray(body);
            JSONArray parts = root.getJSONArray(0);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONArray seg = parts.optJSONArray(i);
                if (seg != null && !seg.isNull(0)) sb.append(seg.optString(0));
            }
            String s = sb.toString().trim();
            return s.isEmpty() ? null : s;
        } catch (Exception e) { return null; }
    }

    static String translateMyMemory(String text) {
        try {
            if (text.length() > 450) text = text.substring(0, 450);
            String url = "https://api.mymemory.translated.net/get?q="
                    + URLEncoder.encode(text, "UTF-8") + "&langpair=en%7Czh-CN";
            JSONObject o = new JSONObject(httpGet(url));
            String s = o.getJSONObject("responseData").optString("translatedText");
            if (s == null || s.isEmpty() || s.contains("MYMEMORY WARNING")
                    || s.contains("INVALID")) return null;
            return s.trim();
        } catch (Exception e) { return null; }
    }

    /** OpenAI 兼容接口：翻译并保留编程术语准确性。 */
    static String translateWithAi(String text, String base, String key, String model) {
        try {
            String b = (base == null || base.trim().isEmpty())
                    ? "https://api.openai.com/v1" : base.trim();
            if (b.endsWith("/")) b = b.substring(0, b.length() - 1);
            String m = (model == null || model.trim().isEmpty()) ? "gpt-4o-mini" : model.trim();
            JSONObject payload = new JSONObject();
            payload.put("model", m);
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content",
                    "你是专业的编程技术翻译。把用户给的 GitHub 项目英文内容翻译成简体中文，"
                    + "编程术语翻译准确（如 framework=框架、repository=仓库、fork=派生、"
                    + "commit=提交、issue=议题），专有名词和代码保留原文。只输出译文，不要解释。"));
            msgs.put(new JSONObject().put("role", "user").put("content", text));
            payload.put("messages", msgs);
            payload.put("temperature", 0.2);
            String body = httpPostJson(b + "/chat/completions", payload.toString(), key.trim());
            JSONObject o = new JSONObject(body);
            String s = o.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content");
            return s == null || s.trim().isEmpty() ? null : s.trim();
        } catch (Exception e) { return null; }
    }

    static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) GitHubReader");
        c.setConnectTimeout(12000);
        c.setReadTimeout(15000);
        return readAll(c);
    }

    static String httpPostJson(String url, String json, String bearer) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        if (bearer != null) c.setRequestProperty("Authorization", "Bearer " + bearer);
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setDoOutput(true);
        try (OutputStream out = c.getOutputStream()) {
            out.write(json.getBytes(StandardCharsets.UTF_8));
        }
        return readAll(c);
    }

    static String readAll(HttpURLConnection c) throws Exception {
        int code = c.getResponseCode();
        InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        return sb.toString();
    }
}
