import java.sql.*;
import java.util.Scanner;

public class MusicCli {
    // 接続先は DbCreate と同じ場所を指定
    private static final String DB_URL = "jdbc:hsqldb:file:db/musicdb;shutdown=true";
    private static final String USER = "SA";
    private static final String PASS = "";

    public static void main(String[] args) {
        // ドライバ確認
        try {
            Class.forName("org.hsqldb.jdbc.JDBCDriver");
        } catch (ClassNotFoundException e) {
            System.err.println("❌ hsqldb.jar が見つかりません。設定を確認してください。");
            return;
        }

        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
            Scanner sc = new Scanner(System.in);
            System.out.println("\n=== 🎵 音楽DB CLIシステム 起動 ===");
            System.out.println("データベースに接続しました。");

            while (true) {
                printMenu();
                String input = sc.nextLine();

                try {
                    if ("1".equals(input)) listSongs(conn);
                    else if ("2".equals(input)) registerSong(conn, sc);
                    else if ("3".equals(input)) createPlaylist(conn, sc);
                    else if ("4".equals(input)) addToPlaylist(conn, sc);
                    else if ("5".equals(input)) showPlaylist(conn, sc);
                    else if ("9".equals(input)) {
                        System.out.println("終了します。");
                        break;
                    } else {
                        System.out.println("⚠️ 無効な入力です。");
                    }
                } catch (SQLException e) {
                    System.err.println("❌ データベースエラーが発生しました: " + e.getMessage());
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void printMenu() {
        System.out.println("\n----------------------------");
        System.out.println("1. 全曲リスト表示");
        System.out.println("2. 新曲の登録 (アーティスト自動判定)");
        System.out.println("3. プレイリスト作成");
        System.out.println("4. プレイリストに曲を追加");
        System.out.println("5. プレイリスト再生確認");
        System.out.println("9. 終了");
        System.out.print("コマンドを入力 >> ");
    }

    // --- 1. 全曲表示 ---
    private static void listSongs(Connection conn) throws SQLException {
        String sql = "SELECT s.song_id, s.title, a.artist_name FROM songs s " +
                     "JOIN artists a ON s.main_artist_id = a.artist_id ORDER BY s.song_id";
        
        System.out.println("\n--- 🎵 登録済み楽曲 ---");
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            boolean exists = false;
            while (rs.next()) {
                exists = true;
                System.out.printf("[%d] %s / %s\n", 
                    rs.getInt("song_id"), rs.getString("title"), rs.getString("artist_name"));
            }
            if (!exists) System.out.println("(データがありません)");
        }
    }

    // --- 2. 曲登録 (表記ゆれ防止ロジック) ---
    private static void registerSong(Connection conn, Scanner sc) throws SQLException {
        System.out.println("\n[新曲登録]");
        System.out.print("アーティスト名: ");
        String artistName = sc.nextLine().trim();
        if (artistName.isEmpty()) return;

        // ★重要: アーティストがいればID取得、いなければ新規作成
        int artistId = getOrCreateArtist(conn, artistName);

        System.out.print("曲名: ");
        String title = sc.nextLine().trim();
        if (title.isEmpty()) return;

        try {
            String sql = "INSERT INTO songs (title, main_artist_id) VALUES (?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, title);
                ps.setInt(2, artistId);
                ps.executeUpdate();
                System.out.println("✅ 登録しました: " + title + " (Artist ID: " + artistId + ")");
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            System.out.println("⚠️ エラー: その曲は既に登録されています (重複禁止)");
        }
    }

    // アーティストID管理メソッド (DB設計の肝)
    private static int getOrCreateArtist(Connection conn, String name) throws SQLException {
        // 検索
        String searchSql = "SELECT artist_id FROM artists WHERE artist_name = ?";
        try (PreparedStatement ps = conn.prepareStatement(searchSql)) {
            ps.setString(1, name);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                System.out.println("ℹ️ 既存のアーティストが見つかりました (ID:" + rs.getInt(1) + ")");
                return rs.getInt(1);
            }
        }
        
        // 新規登録
        String insertSql = "INSERT INTO artists (artist_name) VALUES (?)";
        try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.executeUpdate();
            ResultSet rs = ps.getGeneratedKeys();
            rs.next();
            System.out.println("✨ 新しいアーティストとして登録しました (ID:" + rs.getInt(1) + ")");
            return rs.getInt(1);
        }
    }

    // --- 3. プレイリスト作成 ---
    private static void createPlaylist(Connection conn, Scanner sc) throws SQLException {
        // 簡易化のためユーザーIDは固定(1: user01)とします。実際はログイン処理などで取得します。
        int currentUserId = 0; // DbCreateで入れた佐藤さんのIDを想定（環境によって変わる場合は確認してください）
        
        // ユーザーID確認 (簡易)
        try (ResultSet rs = conn.createStatement().executeQuery("SELECT user_id FROM users LIMIT 1")) {
            if(rs.next()) currentUserId = rs.getInt(1);
            else {
                System.out.println("❌ ユーザーがいません。DbCreateを実行しなおしてください。");
                return;
            }
        }

        System.out.print("新しいプレイリスト名: ");
        String name = sc.nextLine().trim();
        if(name.isEmpty()) return;

        String sql = "INSERT INTO playlists (playlist_name, user_id) VALUES (?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setInt(2, currentUserId);
            ps.executeUpdate();
            System.out.println("✅ プレイリスト作成完了: " + name);
        }
    }

    // --- 4. プレイリストへ追加 ---
    private static void addToPlaylist(Connection conn, Scanner sc) throws SQLException {
        // リスト一覧表示
        System.out.println("--- プレイリスト一覧 ---");
        try (ResultSet rs = conn.createStatement().executeQuery("SELECT playlist_id, playlist_name FROM playlists")) {
            while(rs.next()) System.out.printf("[%d] %s\n", rs.getInt(1), rs.getString(2));
        }

        System.out.print("追加先のプレイリストID >> ");
        String pInput = sc.nextLine();
        if(!pInput.matches("\\d+")) return;
        int pId = Integer.parseInt(pInput);

        // 曲一覧表示 (簡易)
        listSongs(conn);
        System.out.print("追加する曲のID >> ");
        String sInput = sc.nextLine();
        if(!sInput.matches("\\d+")) return;
        int sId = Integer.parseInt(sInput);

        try {
            String sql = "INSERT INTO playlist_songs (playlist_id, song_id) VALUES (?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, pId);
                ps.setInt(2, sId);
                ps.executeUpdate();
                System.out.println("✅ 追加しました！");
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            System.out.println("⚠️ その曲は既に入っています。");
        }
    }

    // --- 5. プレイリスト中身確認 ---
    private static void showPlaylist(Connection conn, Scanner sc) throws SQLException {
        System.out.print("見たいプレイリストID >> ");
        String input = sc.nextLine();
        if(!input.matches("\\d+")) return;
        int pId = Integer.parseInt(input);

        String sql = "SELECT s.title, a.artist_name FROM playlist_songs ps " +
                     "JOIN songs s ON ps.song_id = s.song_id " +
                     "JOIN artists a ON s.main_artist_id = a.artist_id " +
                     "WHERE ps.playlist_id = ?";
        
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, pId);
            ResultSet rs = ps.executeQuery();
            System.out.println("\n--- プレイリストの内容 ---");
            boolean hasSong = false;
            while(rs.next()) {
                hasSong = true;
                System.out.println("▶ " + rs.getString("title") + " - " + rs.getString("artist_name"));
            }
            if(!hasSong) System.out.println("(空です)");
        }
    }
}