/* * 音楽管理データベース構築スクリプト (HSQLDB用)
 * テーマ: 表記ゆれを許さない厳格な整合性管理
 */

-- ====================================================
-- 1. リセット処理 (既存のテーブルを削除)
-- ====================================================
-- 外部キーの依存関係があるため、子テーブルから順に削除する
DROP TABLE song_artists IF EXISTS;
DROP TABLE playlist_songs IF EXISTS;
DROP TABLE song_genres IF EXISTS;
DROP TABLE playlists IF EXISTS;
DROP TABLE songs IF EXISTS;
DROP TABLE artists IF EXISTS;
DROP TABLE genres IF EXISTS;
DROP TABLE users IF EXISTS;


-- ユーザー (作成者)
-- 要件: 名前(user_name)は被っていいが、ログインIDはユニークにする
CREATE TABLE users (
    user_id INTEGER IDENTITY PRIMARY KEY,
    login_id VARCHAR(50) NOT NULL,
    user_name VARCHAR(50) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_login_id UNIQUE (login_id)
);

-- アーティスト
-- 要件: 同名のアーティスト登録はエラーにする (表記ゆれ防止)
CREATE TABLE artists (
    artist_id INTEGER IDENTITY PRIMARY KEY,
    artist_name VARCHAR(100) NOT NULL,
    CONSTRAINT uq_artist_name UNIQUE (artist_name)
);

-- ジャンル
-- 要件: 同名のジャンル登録はエラーにする
CREATE TABLE genres (
    genre_id INTEGER IDENTITY PRIMARY KEY,
    genre_name VARCHAR(50) NOT NULL,
    CONSTRAINT uq_genre_name UNIQUE (genre_name)
);

-- ====================================================
-- 3. トランザクションデータ作成
-- ====================================================

-- 楽曲
-- 要件: 「同じアーティスト」の「同じ曲名」は登録させない
CREATE TABLE songs (
    song_id INTEGER IDENTITY PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    main_artist_id INTEGER NOT NULL,
    release_year INTEGER,
    FOREIGN KEY (main_artist_id) REFERENCES artists(artist_id),
    -- 複合ユニーク制約 (タイトル × アーティストID)
    CONSTRAINT uq_song_identity UNIQUE (title, main_artist_id)
);

-- プレイリスト (ヘッダ情報)
CREATE TABLE playlists (
    playlist_id INTEGER IDENTITY PRIMARY KEY,
    playlist_name VARCHAR(100) NOT NULL,
    user_id INTEGER NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ====================================================
-- 4. 中間テーブル (多対多の実現)
-- ====================================================

-- プレイリストの中身 (どのリストに、どの曲が入っているか)
CREATE TABLE playlist_songs (
    playlist_id INTEGER NOT NULL,
    song_id INTEGER NOT NULL,
    track_order INTEGER, -- 再生順
    added_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (playlist_id) REFERENCES playlists(playlist_id),
    FOREIGN KEY (song_id) REFERENCES songs(song_id),
    PRIMARY KEY (playlist_id, song_id)
);

-- 楽曲への参加アーティスト (Feat.など)
CREATE TABLE song_artists (
    song_id INTEGER NOT NULL,
    artist_id INTEGER NOT NULL,
    role VARCHAR(20) DEFAULT 'Feat', -- Feat, Arranger など
    FOREIGN KEY (song_id) REFERENCES songs(song_id),
    FOREIGN KEY (artist_id) REFERENCES artists(artist_id),
    PRIMARY KEY (song_id, artist_id)
);

-- ====================================================
-- 5. テストデータの投入 (動作確認用)
-- ====================================================

-- アーティスト
INSERT INTO artists (artist_name) VALUES ('King Gnu');
INSERT INTO artists (artist_name) VALUES ('millennium parade');
INSERT INTO artists (artist_name) VALUES ('椎名林檎');

-- ユーザー
INSERT INTO users (login_id, user_name) VALUES ('t_sato', '佐藤');
INSERT INTO users (login_id, user_name) VALUES ('k_suzuki', '鈴木');

-- 楽曲 (IDは自動採番されるが、ここでは推測して登録)
-- King Gnu (ID:0) の曲
INSERT INTO songs (title, main_artist_id) VALUES ('白日', 0);
INSERT INTO songs (title, main_artist_id) VALUES ('一途', 0);
INSERT INTO songs (title, main_artist_id) VALUES ('硝子窓', 0);

-- millennium parade (ID:1) の曲
INSERT INTO songs (title, main_artist_id) VALUES ('Fly with me', 1);

-- Feat情報の登録 (例: 椎名林檎とmillennium paradeのコラボ楽曲があるとする)
INSERT INTO songs (title, main_artist_id) VALUES ('Ｗ●ＲＫ', 1); -- main: millennium parade
INSERT INTO song_artists (song_id, artist_id, role) VALUES (4, 2, 'Feat'); -- Feat: 椎名林檎(ID:2)

-- プレイリスト作成
INSERT INTO playlists (playlist_name, user_id) VALUES ('激アツMix', 0); -- 佐藤さんのリスト
INSERT INTO playlist_songs (playlist_id, song_id, track_order) VALUES (0, 0, 1); -- 白日
INSERT INTO playlist_songs (playlist_id, song_id, track_order) VALUES (0, 4, 2); -- Ｗ●ＲＫ