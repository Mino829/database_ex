import java.sql.*;

public class DbCreate {
    private static final String DB_URL = "jdbc:hsqldb:file:db/musicdb;shutdown=true";
    private static final String USER = "SA";
    private static final String PASS = "";

    public static void main(String[] args) {
        System.out.println(">>> データベース構築を開始します...");

        try {
            Class.forName("org.hsqldb.jdbc.JDBCDriver");
        } catch (ClassNotFoundException e) {
            System.err.println("hsqldb.jar が見つかりません。libフォルダを確認してください。");
            return;
        }

        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS);
             Statement stmt = conn.createStatement()) {

            // ------------------------------------------------
            // 1. リセット (ドロップ)
            // ------------------------------------------------
            String[] dropSqls = {
                "DROP TABLE song_artists IF EXISTS",
                "DROP TABLE playlist_songs IF EXISTS",
                "DROP TABLE song_genres IF EXISTS",
                "DROP TABLE playlists IF EXISTS",
                "DROP TABLE songs IF EXISTS",
                "DROP TABLE artists IF EXISTS",
                "DROP TABLE genres IF EXISTS",
                "DROP TABLE users IF EXISTS"
            };
            for (String sql : dropSqls) stmt.execute(sql);
            System.out.println("✅ 既存テーブルの削除完了");

            // ------------------------------------------------
            // 2. テーブル作成 (クリエイト)
            // ------------------------------------------------
            
            // Users
            stmt.execute("CREATE TABLE users (" +
                         "user_id INTEGER IDENTITY PRIMARY KEY, " +
                         "login_id VARCHAR(50) NOT NULL, " +
                         "user_name VARCHAR(50) NOT NULL, " +
                         "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                         "CONSTRAINT uq_login_id UNIQUE (login_id))");

            // Artists (UNIQUE制約付き)
            stmt.execute("CREATE TABLE artists (" +
                         "artist_id INTEGER IDENTITY PRIMARY KEY, " +
                         "artist_name VARCHAR(100) NOT NULL, " +
                         "CONSTRAINT uq_artist_name UNIQUE (artist_name))");

            // Genres
            stmt.execute("CREATE TABLE genres (" +
                         "genre_id INTEGER IDENTITY PRIMARY KEY, " +
                         "genre_name VARCHAR(50) NOT NULL, " +
                         "CONSTRAINT uq_genre_name UNIQUE (genre_name))");

            // Songs (複合ユニーク制約付き)
            stmt.execute("CREATE TABLE songs (" +
                         "song_id INTEGER IDENTITY PRIMARY KEY, " +
                         "title VARCHAR(100) NOT NULL, " +
                         "main_artist_id INTEGER NOT NULL, " +
                         "release_year INTEGER, " +
                         "FOREIGN KEY (main_artist_id) REFERENCES artists(artist_id), " +
                         "CONSTRAINT uq_song_identity UNIQUE (title, main_artist_id))");

            // Playlists
            stmt.execute("CREATE TABLE playlists (" +
                         "playlist_id INTEGER IDENTITY PRIMARY KEY, " +
                         "playlist_name VARCHAR(100) NOT NULL, " +
                         "user_id INTEGER NOT NULL, " +
                         "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                         "FOREIGN KEY (user_id) REFERENCES users(user_id))");

            // Playlist_Songs (中間テーブル)
            stmt.execute("CREATE TABLE playlist_songs (" +
                         "playlist_id INTEGER NOT NULL, " +
                         "song_id INTEGER NOT NULL, " +
                         "track_order INTEGER, " +
                         "added_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                         "FOREIGN KEY (playlist_id) REFERENCES playlists(playlist_id), " +
                         "FOREIGN KEY (song_id) REFERENCES songs(song_id), " +
                         "PRIMARY KEY (playlist_id, song_id))");

            // Song_Artists (中間テーブル)
            stmt.execute("CREATE TABLE song_artists (" +
                         "song_id INTEGER NOT NULL, " +
                         "artist_id INTEGER NOT NULL, " +
                         "role VARCHAR(20) DEFAULT 'Feat', " +
                         "FOREIGN KEY (song_id) REFERENCES songs(song_id), " +
                         "FOREIGN KEY (artist_id) REFERENCES artists(artist_id), " +
                         "PRIMARY KEY (song_id, artist_id))");

            System.out.println("✅ テーブル作成完了");

            // ------------------------------------------------
            // 3. テストデータ投入 (インサート)
            // ------------------------------------------------
            stmt.execute("INSERT INTO artists (artist_name) VALUES ('King Gnu')");
            stmt.execute("INSERT INTO artists (artist_name) VALUES ('millennium parade')");
            stmt.execute("INSERT INTO users (login_id, user_name) VALUES ('user01', '田中')");
            
            // IDは0から始まると仮定して挿入
            stmt.execute("INSERT INTO songs (title, main_artist_id) VALUES ('白日', 0)");
            stmt.execute("INSERT INTO songs (title, main_artist_id) VALUES ('Fly with me', 1)");
            
            System.out.println("✅ テストデータ投入完了");

            // ------------------------------------------------
            // 4. 結果確認 (セレクト)
            // ------------------------------------------------
            System.out.println("\n--- [DBの中身確認] ---");
            ResultSet rs = stmt.executeQuery(
                "SELECT s.title, a.artist_name FROM songs s JOIN artists a ON s.main_artist_id = a.artist_id"
            );
            while(rs.next()) {
                System.out.println("🎵 " + rs.getString("title") + " / " + rs.getString("artist_name"));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}