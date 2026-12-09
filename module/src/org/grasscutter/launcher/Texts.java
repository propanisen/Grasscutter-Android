package org.grasscutter.launcher;

import java.util.Locale;

/** The window's texts in the 15 text languages the game offers. */
final class Texts {
    static final int TITLE = 0, HINT = 1, LANGUAGE = 2, HOST = 3, PORT = 4, HTTPS = 5, START = 6,
            CHECKING = 7, ONLINE = 8, OFFLINE = 9, PORT_NUMBER = 10, NO_HOST = 11,
            RECOMMENDED = 12, PROXY = 13, HOSTS = 14, RESTART = 15, RULE = 16, RULE_NORMAL = 17,
            RULE_STRICT = 18, LIST_MODE = 19, LIST_DENY = 20, LIST_ALLOW = 21, LIST_OFF = 22,
            O_PROXY = 23, O_RSA = 24, O_SSL = 25, O_NET = 26, O_LOG = 27, O_AB = 28, O_404 = 29,
            O_TIMEOUT = 30, O_CHANNEL = 31, O_CAPTCHA = 32, O_TEST = 33, O_BALL = 34, O_FADE = 35,
            O_PAUSE = 36, O_REALNAME = 37, O_THEME = 38, O_DEBUG = 39, LEGEND = 40, OTHER = 41;

    /** Language codes in menu order, with the name of each language in itself. */
    static final String[] CODES = {
        "en", "de", "fr", "es", "pt", "it", "ru", "tr", "ja", "ko", "zh-Hans", "zh-Hant", "th",
        "vi", "id"
    };
    static final String[] NAMES = {
        "English", "Deutsch", "Français", "Español", "Português", "Italiano", "Русский", "Türkçe",
        "日本語", "한국어", "简体中文", "繁體中文", "ภาษาไทย", "Tiếng Việt", "Bahasa Indonesia"
    };

    private static final String[][] T = {
        { // en
            "Grasscutter", "Connect to the last server or enter another one.", "Language",
            "Server address or IP", "Port", "HTTPS", "Start game", "Checking %s …",
            "Online: version %1$s, %2$d players", "Server not reachable: %s",
            "The port must be a number, e.g. 8088.", "Please enter the server address or IP.",
            "Recommended", "Proxy", "Host list (one per line)",
            "Settings saved, the game restarts …", "Proxy rule", "Normal (game requests only)",
            "Strict (all requests)", "Host list mode", "Blacklist (not redirected)",
            "Whitelist (only these)", "Off", "Redirect to this server", "RSA patch",
            "Accept untrusted HTTPS certificates", "Skip network status check",
            "Block log upload", "Disable A/B test (old login API)", "Fix login 404",
            "Fix connection timeout (old KCP)", "Allow ChannelConfig changes", "Skip captcha",
            "Test server connection", "Floating ball", "Fade floating ball when idle",
            "Pause game while the menu is open", "Skip real-name check (old versions)",
            "Force default theme", "Debug mode", "★ = recommended", "Other"
        },
        { // de
            "Grasscutter", "Mit dem letzten Server verbinden oder einen anderen eingeben.",
            "Sprache", "Serveradresse oder IP", "Port", "HTTPS", "Spiel starten",
            "Prüfe %s …", "Online: Version %1$s, %2$d Spieler", "Server nicht erreichbar: %s",
            "Der Port muss eine Zahl sein, z. B. 8088.", "Bitte Serveradresse oder IP eingeben.",
            "Empfohlen", "Proxy", "Host-Liste (einer pro Zeile)",
            "Einstellungen gespeichert, das Spiel startet neu …", "Proxy-Regel",
            "Normal (nur Spielanfragen)", "Streng (alle Anfragen)", "Modus der Host-Liste",
            "Blacklist (nicht umleiten)", "Whitelist (nur diese)", "Aus",
            "Zu diesem Server umleiten", "RSA-Patch", "Unsichere HTTPS-Zertifikate annehmen",
            "Netzwerk-Statusprüfung überspringen", "Log-Upload blockieren",
            "A/B-Test aus (alte Login-API)", "Login-404 beheben",
            "Verbindungs-Timeout beheben (altes KCP)", "ChannelConfig-Änderungen erlauben",
            "Captcha überspringen", "Serververbindung testen", "Schwebender Knopf",
            "Schwebenden Knopf im Leerlauf ausblenden", "Spiel pausieren, solange das Menü offen ist",
            "Klarnamen-Prüfung überspringen (alte Versionen)", "Standard-Design erzwingen",
            "Debug-Modus", "★ = empfohlen", "Sonstiges"
        },
        { // fr
            "Grasscutter", "Connectez-vous au dernier serveur ou saisissez-en un autre.",
            "Langue", "Adresse du serveur ou IP", "Port", "HTTPS", "Lancer le jeu",
            "Vérification de %s …", "En ligne : version %1$s, %2$d joueurs",
            "Serveur injoignable : %s", "Le port doit être un nombre, p. ex. 8088.",
            "Veuillez saisir l'adresse du serveur ou l'IP.", "Recommandé", "Proxy",
            "Liste d'hôtes (un par ligne)", "Paramètres enregistrés, le jeu redémarre …",
            "Règle du proxy", "Normale (requêtes du jeu uniquement)",
            "Stricte (toutes les requêtes)", "Mode de la liste d'hôtes",
            "Liste noire (non redirigés)", "Liste blanche (uniquement ceux-ci)", "Désactivé",
            "Rediriger vers ce serveur", "Patch RSA", "Accepter les certificats HTTPS non fiables",
            "Ignorer la vérification réseau", "Bloquer l'envoi des journaux",
            "Désactiver le test A/B (ancienne API de connexion)", "Corriger l'erreur 404 de connexion",
            "Corriger le délai de connexion (ancien KCP)", "Autoriser les modifications ChannelConfig",
            "Ignorer le captcha", "Tester la connexion au serveur", "Bouton flottant",
            "Estomper le bouton flottant au repos", "Mettre le jeu en pause quand le menu est ouvert",
            "Ignorer la vérification d'identité (anciennes versions)", "Forcer le thème par défaut",
            "Mode débogage", "★ = recommandé", "Autres"
        },
        { // es
            "Grasscutter", "Conéctate al último servidor o introduce otro.", "Idioma",
            "Dirección del servidor o IP", "Puerto", "HTTPS", "Iniciar juego",
            "Comprobando %s …", "En línea: versión %1$s, %2$d jugadores",
            "Servidor no disponible: %s", "El puerto debe ser un número, p. ej. 8088.",
            "Introduce la dirección del servidor o la IP.", "Recomendado", "Proxy",
            "Lista de hosts (uno por línea)", "Ajustes guardados, el juego se reinicia …",
            "Regla del proxy", "Normal (solo peticiones del juego)",
            "Estricta (todas las peticiones)", "Modo de la lista de hosts",
            "Lista negra (sin redirigir)", "Lista blanca (solo estos)", "Desactivado",
            "Redirigir a este servidor", "Parche RSA", "Aceptar certificados HTTPS no fiables",
            "Omitir la comprobación de red", "Bloquear el envío de registros",
            "Desactivar prueba A/B (API de inicio antigua)", "Corregir error 404 al iniciar sesión",
            "Corregir tiempo de espera (KCP antiguo)", "Permitir cambios de ChannelConfig",
            "Omitir captcha", "Probar la conexión al servidor", "Botón flotante",
            "Atenuar el botón flotante en reposo", "Pausar el juego con el menú abierto",
            "Omitir verificación de identidad (versiones antiguas)", "Forzar tema predeterminado",
            "Modo depuración", "★ = recomendado", "Otros"
        },
        { // pt
            "Grasscutter", "Conecte-se ao último servidor ou digite outro.", "Idioma",
            "Endereço do servidor ou IP", "Porta", "HTTPS", "Iniciar jogo",
            "Verificando %s …", "Online: versão %1$s, %2$d jogadores",
            "Servidor inacessível: %s", "A porta deve ser um número, p. ex. 8088.",
            "Digite o endereço do servidor ou o IP.", "Recomendado", "Proxy",
            "Lista de hosts (um por linha)", "Configurações salvas, o jogo reinicia …",
            "Regra do proxy", "Normal (só pedidos do jogo)", "Estrita (todos os pedidos)",
            "Modo da lista de hosts", "Lista negra (não redirecionados)",
            "Lista branca (só estes)", "Desligado", "Redirecionar para este servidor",
            "Patch RSA", "Aceitar certificados HTTPS não confiáveis",
            "Ignorar verificação de rede", "Bloquear envio de logs",
            "Desativar teste A/B (API de login antiga)", "Corrigir erro 404 no login",
            "Corrigir tempo limite de conexão (KCP antigo)", "Permitir alterações de ChannelConfig",
            "Ignorar captcha", "Testar conexão com o servidor", "Botão flutuante",
            "Esmaecer o botão flutuante quando ocioso", "Pausar o jogo com o menu aberto",
            "Ignorar verificação de nome real (versões antigas)", "Forçar tema padrão",
            "Modo de depuração", "★ = recomendado", "Outros"
        },
        { // it
            "Grasscutter", "Connettiti all'ultimo server o inseriscine un altro.", "Lingua",
            "Indirizzo del server o IP", "Porta", "HTTPS", "Avvia gioco", "Verifica di %s …",
            "Online: versione %1$s, %2$d giocatori", "Server non raggiungibile: %s",
            "La porta deve essere un numero, ad es. 8088.",
            "Inserisci l'indirizzo del server o l'IP.", "Consigliato", "Proxy",
            "Elenco host (uno per riga)", "Impostazioni salvate, il gioco si riavvia …",
            "Regola del proxy", "Normale (solo richieste del gioco)",
            "Rigorosa (tutte le richieste)", "Modalità elenco host",
            "Lista nera (non reindirizzati)", "Lista bianca (solo questi)", "Disattivato",
            "Reindirizza a questo server", "Patch RSA", "Accetta certificati HTTPS non attendibili",
            "Salta il controllo di rete", "Blocca l'invio dei log",
            "Disattiva test A/B (vecchia API di accesso)", "Correggi errore 404 all'accesso",
            "Correggi timeout di connessione (vecchio KCP)", "Consenti modifiche a ChannelConfig",
            "Salta captcha", "Testa la connessione al server", "Pulsante mobile",
            "Sfuma il pulsante mobile quando inattivo", "Metti in pausa il gioco con il menu aperto",
            "Salta verifica del nome reale (vecchie versioni)", "Forza tema predefinito",
            "Modalità debug", "★ = consigliato", "Altro"
        },
        { // ru
            "Grasscutter", "Подключитесь к последнему серверу или введите другой.", "Язык",
            "Адрес сервера или IP", "Порт", "HTTPS", "Начать игру", "Проверка %s …",
            "В сети: версия %1$s, игроков: %2$d", "Сервер недоступен: %s",
            "Порт должен быть числом, например 8088.", "Введите адрес сервера или IP.",
            "Рекомендуемые", "Прокси", "Список хостов (по одному в строке)",
            "Настройки сохранены, игра перезапускается …", "Правило прокси",
            "Обычное (только запросы игры)", "Строгое (все запросы)", "Режим списка хостов",
            "Чёрный список (без перенаправления)", "Белый список (только эти)", "Выкл.",
            "Перенаправлять на этот сервер", "RSA-патч", "Принимать недоверенные HTTPS-сертификаты",
            "Пропустить проверку сети", "Блокировать отправку логов",
            "Отключить A/B-тест (старый API входа)", "Исправить ошибку 404 при входе",
            "Исправить тайм-аут соединения (старый KCP)", "Разрешить изменения ChannelConfig",
            "Пропустить капчу", "Проверять соединение с сервером", "Плавающая кнопка",
            "Делать плавающую кнопку прозрачной в покое", "Ставить игру на паузу при открытом меню",
            "Пропустить проверку личности (старые версии)", "Принудительно стандартная тема",
            "Режим отладки", "★ = рекомендуется", "Прочее"
        },
        { // tr
            "Grasscutter", "Son sunucuya bağlan ya da başka bir sunucu gir.", "Dil",
            "Sunucu adresi veya IP", "Port", "HTTPS", "Oyunu başlat", "%s kontrol ediliyor …",
            "Çevrim içi: sürüm %1$s, %2$d oyuncu", "Sunucuya ulaşılamıyor: %s",
            "Port bir sayı olmalı, ör. 8088.", "Lütfen sunucu adresini veya IP'yi gir.",
            "Önerilen", "Proxy", "Ana bilgisayar listesi (satır başına bir)",
            "Ayarlar kaydedildi, oyun yeniden başlıyor …", "Proxy kuralı",
            "Normal (yalnızca oyun istekleri)", "Katı (tüm istekler)", "Liste modu",
            "Kara liste (yönlendirilmez)", "Beyaz liste (yalnızca bunlar)", "Kapalı",
            "Bu sunucuya yönlendir", "RSA yaması", "Güvenilmeyen HTTPS sertifikalarını kabul et",
            "Ağ durumu kontrolünü atla", "Günlük yüklemesini engelle",
            "A/B testini kapat (eski giriş API'si)", "Giriş 404 hatasını düzelt",
            "Bağlantı zaman aşımını düzelt (eski KCP)", "ChannelConfig değişikliklerine izin ver",
            "Captcha'yı atla", "Sunucu bağlantısını test et", "Kayan düğme",
            "Boştayken kayan düğmeyi soldur", "Menü açıkken oyunu duraklat",
            "Gerçek ad doğrulamasını atla (eski sürümler)", "Varsayılan temayı zorla",
            "Hata ayıklama modu", "★ = önerilen", "Diğer"
        },
        { // ja
            "Grasscutter", "前回のサーバーに接続するか、別のサーバーを入力してください。", "言語",
            "サーバーアドレスまたはIP", "ポート", "HTTPS", "ゲーム開始", "%s を確認中…",
            "オンライン：バージョン %1$s、プレイヤー %2$d 人", "サーバーに接続できません：%s",
            "ポートは数字で入力してください（例：8088）。", "サーバーアドレスまたはIPを入力してください。",
            "推奨", "プロキシ", "ホスト一覧（1行に1つ）", "設定を保存しました。ゲームを再起動します…",
            "プロキシルール", "通常（ゲームのリクエストのみ）", "厳格（すべてのリクエスト）",
            "ホスト一覧のモード", "ブラックリスト（転送しない）", "ホワイトリスト（これだけ）", "オフ",
            "このサーバーへ転送", "RSAパッチ", "信頼されていないHTTPS証明書を許可",
            "ネットワーク状態チェックをスキップ", "ログのアップロードをブロック",
            "A/Bテストを無効化（旧ログインAPI）", "ログイン404を修正",
            "接続タイムアウトを修正（旧KCP）", "ChannelConfigの変更を許可", "キャプチャをスキップ",
            "サーバー接続をテスト", "フローティングボタン", "待機中にフローティングボタンを薄くする",
            "メニュー表示中はゲームを一時停止", "実名認証をスキップ（旧バージョン）",
            "デフォルトテーマを強制", "デバッグモード", "★ = 推奨", "その他"
        },
        { // ko
            "Grasscutter", "마지막 서버에 연결하거나 다른 서버를 입력하세요.", "언어",
            "서버 주소 또는 IP", "포트", "HTTPS", "게임 시작", "%s 확인 중…",
            "온라인: 버전 %1$s, 플레이어 %2$d명", "서버에 연결할 수 없음: %s",
            "포트는 숫자여야 합니다(예: 8088).", "서버 주소 또는 IP를 입력하세요.", "권장",
            "프록시", "호스트 목록(한 줄에 하나)", "설정을 저장했습니다. 게임을 다시 시작합니다…",
            "프록시 규칙", "일반(게임 요청만)", "엄격(모든 요청)", "호스트 목록 모드",
            "블랙리스트(전달 안 함)", "화이트리스트(이것만)", "끄기", "이 서버로 전달", "RSA 패치",
            "신뢰할 수 없는 HTTPS 인증서 허용", "네트워크 상태 확인 건너뛰기", "로그 업로드 차단",
            "A/B 테스트 끄기(이전 로그인 API)", "로그인 404 수정", "연결 시간 초과 수정(이전 KCP)",
            "ChannelConfig 변경 허용", "캡차 건너뛰기", "서버 연결 테스트", "플로팅 버튼",
            "대기 중 플로팅 버튼 흐리게", "메뉴가 열려 있을 때 게임 일시 정지",
            "실명 인증 건너뛰기(이전 버전)", "기본 테마 강제", "디버그 모드", "★ = 권장", "기타"
        },
        { // zh-Hans
            "Grasscutter", "连接上次的服务器，或输入其他服务器。", "语言", "服务器地址或 IP", "端口",
            "HTTPS", "开始游戏", "正在检查 %s …", "在线：版本 %1$s，%2$d 名玩家", "无法连接服务器：%s",
            "端口必须是数字，例如 8088。", "请输入服务器地址或 IP。", "推荐", "代理",
            "主机列表（每行一个）", "设置已保存，游戏正在重启 …", "代理规则", "普通（仅游戏请求）",
            "严格（所有请求）", "主机列表模式", "黑名单（不转发）", "白名单（仅这些）", "关闭",
            "转发到此服务器", "RSA 补丁", "接受不受信任的 HTTPS 证书", "跳过网络状态检查",
            "阻止日志上传", "关闭 A/B 测试（旧登录接口）", "修复登录 404", "修复连接超时（旧 KCP）",
            "允许修改 ChannelConfig", "跳过验证码", "测试服务器连接", "悬浮球", "空闲时悬浮球半透明",
            "打开菜单时暂停游戏", "跳过实名认证（旧版本）", "强制默认主题", "调试模式", "★ = 推荐",
            "其他"
        },
        { // zh-Hant
            "Grasscutter", "連線至上次的伺服器，或輸入其他伺服器。", "語言", "伺服器位址或 IP", "連接埠",
            "HTTPS", "開始遊戲", "正在檢查 %s …", "線上：版本 %1$s，%2$d 名玩家", "無法連線伺服器：%s",
            "連接埠必須是數字，例如 8088。", "請輸入伺服器位址或 IP。", "推薦", "代理",
            "主機清單（每行一個）", "設定已儲存，遊戲正在重新啟動 …", "代理規則", "一般（僅遊戲請求）",
            "嚴格（所有請求）", "主機清單模式", "黑名單（不轉送）", "白名單（僅這些）", "關閉",
            "轉送至此伺服器", "RSA 修補", "接受不受信任的 HTTPS 憑證", "略過網路狀態檢查",
            "封鎖日誌上傳", "關閉 A/B 測試（舊登入介面）", "修正登入 404", "修正連線逾時（舊 KCP）",
            "允許修改 ChannelConfig", "略過驗證碼", "測試伺服器連線", "懸浮球", "閒置時懸浮球半透明",
            "開啟選單時暫停遊戲", "略過實名認證（舊版本）", "強制預設主題", "偵錯模式", "★ = 推薦",
            "其他"
        },
        { // th
            "Grasscutter", "เชื่อมต่อเซิร์ฟเวอร์ล่าสุด หรือป้อนเซิร์ฟเวอร์อื่น", "ภาษา",
            "ที่อยู่เซิร์ฟเวอร์หรือ IP", "พอร์ต", "HTTPS", "เริ่มเกม", "กำลังตรวจสอบ %s …",
            "ออนไลน์: เวอร์ชัน %1$s, ผู้เล่น %2$d คน", "เชื่อมต่อเซิร์ฟเวอร์ไม่ได้: %s",
            "พอร์ตต้องเป็นตัวเลข เช่น 8088", "โปรดป้อนที่อยู่เซิร์ฟเวอร์หรือ IP", "แนะนำ", "พร็อกซี",
            "รายการโฮสต์ (บรรทัดละหนึ่ง)", "บันทึกการตั้งค่าแล้ว เกมกำลังเริ่มใหม่ …", "กฎพร็อกซี",
            "ปกติ (เฉพาะคำขอของเกม)", "เข้มงวด (ทุกคำขอ)", "โหมดรายการโฮสต์",
            "บัญชีดำ (ไม่ส่งต่อ)", "บัญชีขาว (เฉพาะรายการนี้)", "ปิด", "ส่งต่อไปยังเซิร์ฟเวอร์นี้",
            "แพตช์ RSA", "ยอมรับใบรับรอง HTTPS ที่ไม่น่าเชื่อถือ", "ข้ามการตรวจสอบสถานะเครือข่าย",
            "บล็อกการอัปโหลดบันทึก", "ปิดการทดสอบ A/B (API เข้าสู่ระบบแบบเก่า)",
            "แก้ไขข้อผิดพลาด 404 ตอนเข้าสู่ระบบ", "แก้ไขการหมดเวลาเชื่อมต่อ (KCP แบบเก่า)",
            "อนุญาตให้แก้ไข ChannelConfig", "ข้ามแคปช่า", "ทดสอบการเชื่อมต่อเซิร์ฟเวอร์", "ปุ่มลอย",
            "ทำให้ปุ่มลอยจางลงเมื่อไม่ได้ใช้", "หยุดเกมชั่วคราวขณะเปิดเมนู",
            "ข้ามการยืนยันชื่อจริง (เวอร์ชันเก่า)", "บังคับใช้ธีมเริ่มต้น", "โหมดดีบัก", "★ = แนะนำ",
            "อื่น ๆ"
        },
        { // vi
            "Grasscutter", "Kết nối máy chủ lần trước hoặc nhập máy chủ khác.", "Ngôn ngữ",
            "Địa chỉ máy chủ hoặc IP", "Cổng", "HTTPS", "Bắt đầu chơi", "Đang kiểm tra %s …",
            "Trực tuyến: phiên bản %1$s, %2$d người chơi", "Không kết nối được máy chủ: %s",
            "Cổng phải là số, ví dụ 8088.", "Vui lòng nhập địa chỉ máy chủ hoặc IP.", "Đề xuất",
            "Proxy", "Danh sách máy chủ (mỗi dòng một)", "Đã lưu cài đặt, trò chơi đang khởi động lại …",
            "Quy tắc proxy", "Thường (chỉ yêu cầu của game)", "Nghiêm ngặt (mọi yêu cầu)",
            "Chế độ danh sách", "Danh sách đen (không chuyển hướng)", "Danh sách trắng (chỉ các mục này)",
            "Tắt", "Chuyển hướng đến máy chủ này", "Bản vá RSA",
            "Chấp nhận chứng chỉ HTTPS không tin cậy", "Bỏ qua kiểm tra mạng", "Chặn tải nhật ký lên",
            "Tắt thử nghiệm A/B (API đăng nhập cũ)", "Sửa lỗi 404 khi đăng nhập",
            "Sửa lỗi hết thời gian kết nối (KCP cũ)", "Cho phép sửa ChannelConfig", "Bỏ qua captcha",
            "Kiểm tra kết nối máy chủ", "Nút nổi", "Làm mờ nút nổi khi không dùng",
            "Tạm dừng game khi mở menu", "Bỏ qua xác minh tên thật (bản cũ)", "Buộc dùng giao diện mặc định",
            "Chế độ gỡ lỗi", "★ = đề xuất", "Khác"
        },
        { // id
            "Grasscutter", "Sambungkan ke server terakhir atau masukkan server lain.", "Bahasa",
            "Alamat server atau IP", "Port", "HTTPS", "Mulai game", "Memeriksa %s …",
            "Online: versi %1$s, %2$d pemain", "Server tidak dapat dijangkau: %s",
            "Port harus berupa angka, mis. 8088.", "Masukkan alamat server atau IP.", "Disarankan",
            "Proxy", "Daftar host (satu per baris)", "Pengaturan disimpan, game dimulai ulang …",
            "Aturan proxy", "Normal (hanya permintaan game)", "Ketat (semua permintaan)",
            "Mode daftar host", "Daftar hitam (tidak dialihkan)", "Daftar putih (hanya ini)",
            "Mati", "Alihkan ke server ini", "Patch RSA", "Terima sertifikat HTTPS tidak tepercaya",
            "Lewati pemeriksaan jaringan", "Blokir unggahan log",
            "Matikan uji A/B (API login lama)", "Perbaiki error 404 saat login",
            "Perbaiki batas waktu koneksi (KCP lama)", "Izinkan perubahan ChannelConfig",
            "Lewati captcha", "Uji koneksi server", "Tombol mengambang",
            "Pudarkan tombol mengambang saat diam", "Jeda game saat menu terbuka",
            "Lewati verifikasi nama asli (versi lama)", "Paksa tema bawaan", "Mode debug",
            "★ = disarankan", "Lainnya"
        },
    };

    private static int lang;

    private Texts() {}

    static void set(int index) {
        lang = index >= 0 && index < CODES.length ? index : 0;
    }

    static int current() {
        return lang;
    }

    static String get(int key) {
        return T[lang][key];
    }

    static String format(int key, Object... args) {
        return String.format(Locale.ROOT, T[lang][key], args);
    }

    /** The menu index for the phone's language; English when the game does not offer it. */
    static int forLocale(Locale locale) {
        String l = locale.getLanguage();
        if ("zh".equals(l)) {
            String script = locale.getScript();
            String country = locale.getCountry();
            boolean traditional = "Hant".equals(script)
                    || (script.isEmpty() && ("TW".equals(country) || "HK".equals(country)
                            || "MO".equals(country)));
            return indexOf(traditional ? "zh-Hant" : "zh-Hans");
        }
        if ("in".equals(l)) l = "id";
        int i = indexOf(l);
        return i < 0 ? 0 : i;
    }

    static int indexOf(String code) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(code)) return i;
        return -1;
    }

    /** Every language has a text for every key; used by the build's self-test. */
    static String check() {
        int keys = OTHER + 1;
        if (T.length != CODES.length || NAMES.length != CODES.length) return "language count";
        for (int i = 0; i < T.length; i++) {
            if (T[i].length != keys) return CODES[i] + " has " + T[i].length + " texts, not " + keys;
        }
        return null;
    }
}
