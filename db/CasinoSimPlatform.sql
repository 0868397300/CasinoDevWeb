/* ============================================================
   CASINO-STYLE GAME PLATFORM (SIMULATION - VIRTUAL CHIPS ONLY)
   FULL SQL SERVER SCRIPT - FINAL FIXED (NO MULTIPLE CASCADE PATHS)
   Date: 2026-01-09
   Compatible: SQL Server 2019+ (works on 2022)
   ============================================================ */

SET NOCOUNT ON;
SET XACT_ABORT ON;
GO

/* =========================
   0) (OPTIONAL) DROP DATABASE (for clean rerun)
   Uncomment to reset completely
   ========================= */
-- USE master;
-- GO
-- IF DB_ID(N'CasinoSimPlatform') IS NOT NULL
-- BEGIN
--     ALTER DATABASE CasinoSimPlatform SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
--     DROP DATABASE CasinoSimPlatform;
-- END
-- GO

/* =========================
   1) CREATE DATABASE
   ========================= */
IF DB_ID(N'CasinoSimPlatform') IS NULL
BEGIN
    CREATE DATABASE [CasinoSimPlatform];
END
GO

USE [CasinoSimPlatform];
GO

/* =========================
   2) SCHEMAS
   ========================= */
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = 'core')    EXEC('CREATE SCHEMA core AUTHORIZATION dbo;');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = 'game')    EXEC('CREATE SCHEMA game AUTHORIZATION dbo;');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = 'wallet')  EXEC('CREATE SCHEMA wallet AUTHORIZATION dbo;');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = 'payment') EXEC('CREATE SCHEMA payment AUTHORIZATION dbo;');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = 'promo')   EXEC('CREATE SCHEMA promo AUTHORIZATION dbo;');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = 'support') EXEC('CREATE SCHEMA support AUTHORIZATION dbo;');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = 'risk')    EXEC('CREATE SCHEMA risk AUTHORIZATION dbo;');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = 'admin')   EXEC('CREATE SCHEMA admin AUTHORIZATION dbo;');
GO

/* ============================================================
   3) CORE: IDENTITY & SECURITY
   ============================================================ */

IF OBJECT_ID('core.users','U') IS NULL
BEGIN
    CREATE TABLE core.users (
        id               bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_users PRIMARY KEY,
        public_id        uniqueidentifier NOT NULL CONSTRAINT DF_users_public_id DEFAULT NEWSEQUENTIALID(),
        username         nvarchar(50) NOT NULL,
        email            nvarchar(254) NULL,
        phone            nvarchar(20) NULL,
        status           nvarchar(20) NOT NULL CONSTRAINT DF_users_status DEFAULT N'ACTIVE',
        created_at       datetime2(3) NOT NULL CONSTRAINT DF_users_created_at DEFAULT SYSUTCDATETIME(),
        updated_at       datetime2(3) NULL,
        last_login_at    datetime2(3) NULL
    );

    ALTER TABLE core.users
      ADD CONSTRAINT UQ_users_public_id UNIQUE (public_id);

    CREATE UNIQUE INDEX UX_users_username ON core.users(username);
    CREATE UNIQUE INDEX UX_users_email    ON core.users(email) WHERE email IS NOT NULL;
    CREATE UNIQUE INDEX UX_users_phone    ON core.users(phone) WHERE phone IS NOT NULL;

    ALTER TABLE core.users
      ADD CONSTRAINT CK_users_status CHECK (status IN (N'ACTIVE', N'LOCKED', N'BANNED'));
END
GO

IF OBJECT_ID('core.user_credentials','U') IS NULL
BEGIN
    CREATE TABLE core.user_credentials (
        user_id              bigint NOT NULL CONSTRAINT PK_user_credentials PRIMARY KEY,
        password_hash        nvarchar(255) NOT NULL,
        password_changed_at  datetime2(3) NOT NULL CONSTRAINT DF_user_credentials_pwd_changed DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE core.user_credentials
      ADD CONSTRAINT FK_user_credentials_user
      FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;
END
GO

IF OBJECT_ID('core.roles','U') IS NULL
BEGIN
    CREATE TABLE core.roles (
        id     bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_roles PRIMARY KEY,
        code   nvarchar(50) NOT NULL,
        name   nvarchar(100) NOT NULL
    );
    CREATE UNIQUE INDEX UX_roles_code ON core.roles(code);
END
GO

IF OBJECT_ID('core.user_roles','U') IS NULL
BEGIN
    CREATE TABLE core.user_roles (
        user_id bigint NOT NULL,
        role_id bigint NOT NULL,
        CONSTRAINT PK_user_roles PRIMARY KEY (user_id, role_id),
        CONSTRAINT FK_user_roles_user FOREIGN KEY (user_id) REFERENCES core.users(id) ON DELETE CASCADE,
        CONSTRAINT FK_user_roles_role FOREIGN KEY (role_id) REFERENCES core.roles(id) ON DELETE CASCADE
    );
END
GO

IF OBJECT_ID('core.user_devices','U') IS NULL
BEGIN
    CREATE TABLE core.user_devices (
        id                 uniqueidentifier NOT NULL CONSTRAINT PK_user_devices PRIMARY KEY DEFAULT NEWSEQUENTIALID(),
        user_id             bigint NOT NULL,
        device_fingerprint  nvarchar(128) NOT NULL,
        platform            nvarchar(20) NOT NULL,
        last_seen_at        datetime2(3) NOT NULL CONSTRAINT DF_user_devices_last_seen DEFAULT SYSUTCDATETIME(),
        created_at          datetime2(3) NOT NULL CONSTRAINT DF_user_devices_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE core.user_devices
      ADD CONSTRAINT FK_user_devices_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    CREATE INDEX IX_user_devices_user ON core.user_devices(user_id);
    CREATE INDEX IX_user_devices_last_seen ON core.user_devices(last_seen_at);

    ALTER TABLE core.user_devices
      ADD CONSTRAINT CK_user_devices_platform CHECK (platform IN (N'WEB', N'ANDROID', N'IOS'));
END
GO

IF OBJECT_ID('core.refresh_tokens','U') IS NULL
BEGIN
    CREATE TABLE core.refresh_tokens (
        id           uniqueidentifier NOT NULL CONSTRAINT PK_refresh_tokens PRIMARY KEY DEFAULT NEWSEQUENTIALID(),
        user_id       bigint NOT NULL,
        token_hash    nvarchar(200) NOT NULL,
        expires_at    datetime2(3) NOT NULL,
        revoked_at    datetime2(3) NULL,
        device_id     uniqueidentifier NULL,
        created_at    datetime2(3) NOT NULL CONSTRAINT DF_refresh_tokens_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE core.refresh_tokens
      ADD CONSTRAINT FK_refresh_tokens_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    -- FIX: NO ACTION to avoid multiple cascade paths (users -> devices -> refresh_tokens)
    ALTER TABLE core.refresh_tokens
      ADD CONSTRAINT FK_refresh_tokens_device FOREIGN KEY(device_id) REFERENCES core.user_devices(id) ON DELETE NO ACTION;

    CREATE UNIQUE INDEX UX_refresh_tokens_token_hash ON core.refresh_tokens(token_hash);
    CREATE INDEX IX_refresh_tokens_user ON core.refresh_tokens(user_id);
    CREATE INDEX IX_refresh_tokens_expires ON core.refresh_tokens(expires_at);
END
GO

IF OBJECT_ID('core.otp_requests','U') IS NULL
BEGIN
    CREATE TABLE core.otp_requests (
        id           uniqueidentifier NOT NULL CONSTRAINT PK_otp_requests PRIMARY KEY DEFAULT NEWSEQUENTIALID(),
        user_id       bigint NULL,
        channel       nvarchar(10) NOT NULL,
        otp_hash      nvarchar(200) NOT NULL,
        expires_at    datetime2(3) NOT NULL,
        consumed_at   datetime2(3) NULL,
        created_at    datetime2(3) NOT NULL CONSTRAINT DF_otp_requests_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE core.otp_requests
      ADD CONSTRAINT FK_otp_requests_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE SET NULL;

    ALTER TABLE core.otp_requests
      ADD CONSTRAINT CK_otp_requests_channel CHECK (channel IN (N'EMAIL', N'SMS'));

    CREATE INDEX IX_otp_requests_user ON core.otp_requests(user_id);
    CREATE INDEX IX_otp_requests_expires ON core.otp_requests(expires_at);
END
GO

IF OBJECT_ID('core.security_events','U') IS NULL
BEGIN
    CREATE TABLE core.security_events (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_security_events PRIMARY KEY,
        user_id      bigint NULL,
        type         nvarchar(50) NOT NULL,
        ip           nvarchar(64) NULL,
        user_agent   nvarchar(400) NULL,
        created_at   datetime2(3) NOT NULL CONSTRAINT DF_security_events_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE core.security_events
      ADD CONSTRAINT FK_security_events_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE SET NULL;

    CREATE INDEX IX_security_events_user ON core.security_events(user_id);
    CREATE INDEX IX_security_events_time ON core.security_events(created_at);
END
GO

/* ============================================================
   4) GAME: CATALOG + CONFIG
   ============================================================ */

IF OBJECT_ID('game.game_types','U') IS NULL
BEGIN
    CREATE TABLE game.game_types (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_types PRIMARY KEY,
        code        nvarchar(50) NOT NULL,
        name        nvarchar(100) NOT NULL,
        description nvarchar(500) NULL,
        is_active   bit NOT NULL CONSTRAINT DF_game_types_active DEFAULT 1
    );
    CREATE UNIQUE INDEX UX_game_types_code ON game.game_types(code);
END
GO

IF OBJECT_ID('game.game_categories','U') IS NULL
BEGIN
    CREATE TABLE game.game_categories (
        id            bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_categories PRIMARY KEY,
        code          nvarchar(50) NOT NULL,
        name          nvarchar(100) NOT NULL,
        icon_url      nvarchar(500) NULL,
        banner_url    nvarchar(500) NULL,
        display_order int NOT NULL CONSTRAINT DF_game_categories_order DEFAULT 0,
        is_active     bit NOT NULL CONSTRAINT DF_game_categories_active DEFAULT 1
    );
    CREATE UNIQUE INDEX UX_game_categories_code ON game.game_categories(code);
END
GO

/* --- Added 2026-01-18: image columns for categories (safe rerun) --- */
IF COL_LENGTH('game.game_categories','icon_url') IS NULL
    ALTER TABLE game.game_categories ADD icon_url nvarchar(500) NULL;
IF COL_LENGTH('game.game_categories','banner_url') IS NULL
    ALTER TABLE game.game_categories ADD banner_url nvarchar(500) NULL;
GO

IF OBJECT_ID('game.game_providers','U') IS NULL
BEGIN
    CREATE TABLE game.game_providers (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_providers PRIMARY KEY,
        code        nvarchar(50) NOT NULL,
        name        nvarchar(100) NOT NULL,
        website     nvarchar(255) NULL,
        logo_url    nvarchar(500) NULL,
        banner_url  nvarchar(500) NULL,
        is_active   bit NOT NULL CONSTRAINT DF_game_providers_active DEFAULT 1
    );
    CREATE UNIQUE INDEX UX_game_providers_code ON game.game_providers(code);
END
GO

/* --- Added 2026-01-18: image columns for providers (safe rerun) --- */
IF COL_LENGTH('game.game_providers','logo_url') IS NULL
    ALTER TABLE game.game_providers ADD logo_url nvarchar(500) NULL;
IF COL_LENGTH('game.game_providers','banner_url') IS NULL
    ALTER TABLE game.game_providers ADD banner_url nvarchar(500) NULL;
GO


IF OBJECT_ID('game.games','U') IS NULL
BEGIN
    CREATE TABLE game.games (
        id            bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_games PRIMARY KEY,
        code          nvarchar(80) NOT NULL,
        name          nvarchar(150) NOT NULL,
        thumbnail_url nvarchar(500) NULL,
        banner_url    nvarchar(500) NULL,
        category_id   bigint NOT NULL,
        provider_id   bigint NOT NULL,
        game_type_id  bigint NOT NULL,
        status        nvarchar(20) NOT NULL CONSTRAINT DF_games_status DEFAULT N'ACTIVE',
        min_bet       bigint NOT NULL CONSTRAINT DF_games_minbet DEFAULT 10,
        max_bet       bigint NOT NULL CONSTRAINT DF_games_maxbet DEFAULT 10000,
        has_demo      bit NOT NULL CONSTRAINT DF_games_has_demo DEFAULT 1,
        created_at    datetime2(3) NOT NULL CONSTRAINT DF_games_created DEFAULT SYSUTCDATETIME(),
        updated_at    datetime2(3) NULL
    );

    ALTER TABLE game.games
      ADD CONSTRAINT FK_games_category FOREIGN KEY(category_id) REFERENCES game.game_categories(id);

    ALTER TABLE game.games
      ADD CONSTRAINT FK_games_provider FOREIGN KEY(provider_id) REFERENCES game.game_providers(id);

    ALTER TABLE game.games
      ADD CONSTRAINT FK_games_type FOREIGN KEY(game_type_id) REFERENCES game.game_types(id);

    CREATE UNIQUE INDEX UX_games_code ON game.games(code);
    CREATE INDEX IX_games_cat ON game.games(category_id);
    CREATE INDEX IX_games_provider ON game.games(provider_id);
    CREATE INDEX IX_games_type ON game.games(game_type_id);

    ALTER TABLE game.games
      ADD CONSTRAINT CK_games_status CHECK (status IN (N'ACTIVE', N'MAINTENANCE', N'COMINGSOON'));


END
GO

/* --- Added 2026-01-18: image columns for games (safe rerun) --- */
IF COL_LENGTH('game.games','thumbnail_url') IS NULL
    ALTER TABLE game.games ADD thumbnail_url nvarchar(500) NULL;
IF COL_LENGTH('game.games','banner_url') IS NULL
    ALTER TABLE game.games ADD banner_url nvarchar(500) NULL;
GO

IF OBJECT_ID('game.game_assets','U') IS NULL
BEGIN
    CREATE TABLE game.game_assets (
        id         bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_assets PRIMARY KEY,
        game_id    bigint NOT NULL,
        type       nvarchar(20) NOT NULL,
        url        nvarchar(500) NOT NULL,
        sort_order int NOT NULL CONSTRAINT DF_game_assets_sort DEFAULT 0
    );
    ALTER TABLE game.game_assets
      ADD CONSTRAINT FK_game_assets_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE;

    CREATE INDEX IX_game_assets_game ON game.game_assets(game_id);

    ALTER TABLE game.game_assets
      ADD CONSTRAINT CK_game_assets_type CHECK (type IN (N'THUMBNAIL', N'BANNER', N'SCREENSHOT'));
END
GO

IF OBJECT_ID('game.game_tags','U') IS NULL
BEGIN
    CREATE TABLE game.game_tags (
        id   bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_tags PRIMARY KEY,
        code nvarchar(50) NOT NULL,
        name nvarchar(100) NOT NULL
    );
    CREATE UNIQUE INDEX UX_game_tags_code ON game.game_tags(code);
END
GO

IF OBJECT_ID('game.game_tag_map','U') IS NULL
BEGIN
    CREATE TABLE game.game_tag_map (
        game_id bigint NOT NULL,
        tag_id  bigint NOT NULL,
        CONSTRAINT PK_game_tag_map PRIMARY KEY (game_id, tag_id),
        CONSTRAINT FK_game_tag_map_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE,
        CONSTRAINT FK_game_tag_map_tag  FOREIGN KEY(tag_id)  REFERENCES game.game_tags(id) ON DELETE CASCADE
    );
END
GO

IF OBJECT_ID('game.user_favorites','U') IS NULL
BEGIN
    CREATE TABLE game.user_favorites (
        user_id    bigint NOT NULL,
        game_id    bigint NOT NULL,
        created_at datetime2(3) NOT NULL CONSTRAINT DF_user_favorites_created DEFAULT SYSUTCDATETIME(),
        CONSTRAINT PK_user_favorites PRIMARY KEY (user_id, game_id),
        CONSTRAINT FK_user_favorites_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE,
        CONSTRAINT FK_user_favorites_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE
    );
    CREATE INDEX IX_user_favorites_game ON game.user_favorites(game_id);
END
GO

IF OBJECT_ID('game.user_recent_games','U') IS NULL
BEGIN
    CREATE TABLE game.user_recent_games (
        user_id        bigint NOT NULL,
        game_id        bigint NOT NULL,
        last_played_at datetime2(3) NOT NULL CONSTRAINT DF_user_recent_last DEFAULT SYSUTCDATETIME(),
        CONSTRAINT PK_user_recent_games PRIMARY KEY (user_id, game_id),
        CONSTRAINT FK_user_recent_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE,
        CONSTRAINT FK_user_recent_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE
    );
END
GO

IF OBJECT_ID('game.game_rule_sets','U') IS NULL
BEGIN
    CREATE TABLE game.game_rule_sets (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_rule_sets PRIMARY KEY,
        game_id     bigint NOT NULL,
        version     int NOT NULL,
        config_json nvarchar(max) NOT NULL,
        is_active   bit NOT NULL CONSTRAINT DF_game_rule_sets_active DEFAULT 0,
        created_at  datetime2(3) NOT NULL CONSTRAINT DF_game_rule_sets_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE game.game_rule_sets
      ADD CONSTRAINT FK_game_rule_sets_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE;

    ALTER TABLE game.game_rule_sets
      ADD CONSTRAINT CK_game_rule_sets_json CHECK (ISJSON(config_json) = 1);

    CREATE INDEX IX_game_rule_sets_game ON game.game_rule_sets(game_id);
    CREATE UNIQUE INDEX UX_game_rule_sets_game_version ON game.game_rule_sets(game_id, version);
END
GO

IF OBJECT_ID('game.odds_profiles','U') IS NULL
BEGIN
    CREATE TABLE game.odds_profiles (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_odds_profiles PRIMARY KEY,
        code        nvarchar(50) NOT NULL,
        name        nvarchar(100) NOT NULL,
        params_json nvarchar(max) NOT NULL,
        is_active   bit NOT NULL CONSTRAINT DF_odds_profiles_active DEFAULT 1,
        created_at  datetime2(3) NOT NULL CONSTRAINT DF_odds_profiles_created DEFAULT SYSUTCDATETIME()
    );
    CREATE UNIQUE INDEX UX_odds_profiles_code ON game.odds_profiles(code);
    ALTER TABLE game.odds_profiles
      ADD CONSTRAINT CK_odds_profiles_json CHECK (ISJSON(params_json) = 1);
END
GO

/* ============================================================
   5) GAME: ROOMS + BINDINGS + ROUNDS/BETS + EVENTS
   ============================================================ */

IF OBJECT_ID('game.game_rooms','U') IS NULL
BEGIN
    CREATE TABLE game.game_rooms (
        id           bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_rooms PRIMARY KEY,
        game_id       bigint NOT NULL,
        room_code     nvarchar(50) NOT NULL,
        name          nvarchar(120) NOT NULL,
        status        nvarchar(20) NOT NULL CONSTRAINT DF_game_rooms_status DEFAULT N'ACTIVE',
        mode          nvarchar(10) NOT NULL CONSTRAINT DF_game_rooms_mode DEFAULT N'CHIP',
        min_bet       bigint NOT NULL CONSTRAINT DF_game_rooms_minbet DEFAULT 10,
        max_bet       bigint NOT NULL CONSTRAINT DF_game_rooms_maxbet DEFAULT 10000,
        max_players   int NOT NULL CONSTRAINT DF_game_rooms_maxplayers DEFAULT 50,
        created_at    datetime2(3) NOT NULL CONSTRAINT DF_game_rooms_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE game.game_rooms
      ADD CONSTRAINT FK_game_rooms_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE;

    CREATE UNIQUE INDEX UX_game_rooms_code ON game.game_rooms(game_id, room_code);
    CREATE INDEX IX_game_rooms_game ON game.game_rooms(game_id);

    ALTER TABLE game.game_rooms
      ADD CONSTRAINT CK_game_rooms_status CHECK (status IN (N'ACTIVE', N'MAINTENANCE'));

    ALTER TABLE game.game_rooms
      ADD CONSTRAINT CK_game_rooms_mode CHECK (mode IN (N'DEMO', N'CHIP'));
END
GO

IF OBJECT_ID('game.game_rule_bindings','U') IS NULL
BEGIN
    CREATE TABLE game.game_rule_bindings (
        id             bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_rule_bindings PRIMARY KEY,
        game_id         bigint NOT NULL,
        room_id         bigint NULL,
        ruleset_id      bigint NOT NULL,
        odds_profile_id bigint NULL,
        created_at      datetime2(3) NOT NULL CONSTRAINT DF_game_rule_bindings_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE game.game_rule_bindings
      ADD CONSTRAINT FK_game_rule_bindings_game
      FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE;

    -- FIX: NO ACTION to avoid multiple cascade paths
    ALTER TABLE game.game_rule_bindings
      ADD CONSTRAINT FK_game_rule_bindings_ruleset
      FOREIGN KEY(ruleset_id) REFERENCES game.game_rule_sets(id) ON DELETE NO ACTION;

    -- FIX: NO ACTION to avoid multiple cascade paths
    ALTER TABLE game.game_rule_bindings
      ADD CONSTRAINT FK_game_rule_bindings_room
      FOREIGN KEY(room_id) REFERENCES game.game_rooms(id) ON DELETE NO ACTION;

    ALTER TABLE game.game_rule_bindings
      ADD CONSTRAINT FK_game_rule_bindings_odds
      FOREIGN KEY(odds_profile_id) REFERENCES game.odds_profiles(id) ON DELETE SET NULL;

    CREATE INDEX IX_game_rule_bindings_game ON game.game_rule_bindings(game_id);
END
GO

IF OBJECT_ID('game.room_members','U') IS NULL
BEGIN
    CREATE TABLE game.room_members (
        id         bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_room_members PRIMARY KEY,
        room_id    bigint NOT NULL,
        user_id    bigint NOT NULL,
        seat_no    int NULL,
        joined_at  datetime2(3) NOT NULL CONSTRAINT DF_room_members_joined DEFAULT SYSUTCDATETIME(),
        left_at    datetime2(3) NULL,
        last_seen_at datetime2(3) NOT NULL CONSTRAINT DF_room_members_last_seen DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE game.room_members
      ADD CONSTRAINT FK_room_members_room FOREIGN KEY(room_id) REFERENCES game.game_rooms(id) ON DELETE CASCADE;

    ALTER TABLE game.room_members
      ADD CONSTRAINT FK_room_members_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    CREATE INDEX IX_room_members_room ON game.room_members(room_id);
    CREATE INDEX IX_room_members_user ON game.room_members(user_id);
END
GO

-- Rounds (IMPORTANT: fixed FK to rooms = NO ACTION)
IF OBJECT_ID('game.game_rounds','U') IS NULL
BEGIN
    CREATE TABLE game.game_rounds (
        id            bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_rounds PRIMARY KEY,
        game_id        bigint NOT NULL,
        room_id        bigint NULL,
        round_no       bigint NOT NULL,
        status         nvarchar(20) NOT NULL CONSTRAINT DF_game_rounds_status DEFAULT N'OPEN',
        opened_at      datetime2(3) NOT NULL CONSTRAINT DF_game_rounds_opened DEFAULT SYSUTCDATETIME(),
        close_bets_at  datetime2(3) NULL,
        settled_at     datetime2(3) NULL,
        outcome_json   nvarchar(max) NULL
    );

    ALTER TABLE game.game_rounds
      ADD CONSTRAINT FK_game_rounds_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE;

    -- FIX: NO ACTION (not SET NULL) to avoid multiple cascade paths
    ALTER TABLE game.game_rounds
      ADD CONSTRAINT FK_game_rounds_room FOREIGN KEY(room_id) REFERENCES game.game_rooms(id) ON DELETE NO ACTION;

    ALTER TABLE game.game_rounds
      ADD CONSTRAINT CK_game_rounds_status CHECK (status IN (N'OPEN', N'BETTING', N'CLOSED', N'REVEAL', N'SETTLED', N'CANCELED'));

    ALTER TABLE game.game_rounds
      ADD CONSTRAINT CK_game_rounds_outcome_json CHECK (outcome_json IS NULL OR ISJSON(outcome_json) = 1);

    CREATE INDEX IX_game_rounds_game ON game.game_rounds(game_id);
    CREATE INDEX IX_game_rounds_room ON game.game_rounds(room_id);
END
GO

-- Filtered unique indexes for rounds
IF EXISTS (SELECT 1 FROM sys.indexes WHERE name='UX_game_rounds_unique_no' AND object_id=OBJECT_ID('game.game_rounds'))
    DROP INDEX UX_game_rounds_unique_no ON game.game_rounds;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name='UX_game_rounds_game_room_no' AND object_id=OBJECT_ID('game.game_rounds'))
BEGIN
    CREATE UNIQUE INDEX UX_game_rounds_game_room_no
    ON game.game_rounds(game_id, room_id, round_no)
    WHERE room_id IS NOT NULL;
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name='UX_game_rounds_game_no_room_no' AND object_id=OBJECT_ID('game.game_rounds'))
BEGIN
    CREATE UNIQUE INDEX UX_game_rounds_game_no_room_no
    ON game.game_rounds(game_id, round_no)
    WHERE room_id IS NULL;
END
GO

IF OBJECT_ID('game.bets','U') IS NULL
BEGIN
    CREATE TABLE game.bets (
        id                bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_bets PRIMARY KEY,
        round_id          bigint NOT NULL,
        user_id           bigint NOT NULL,
        total_stake       bigint NOT NULL,
        status            nvarchar(20) NOT NULL CONSTRAINT DF_bets_status DEFAULT N'PLACED',
        placed_at         datetime2(3) NOT NULL CONSTRAINT DF_bets_placed DEFAULT SYSUTCDATETIME(),
        settled_at        datetime2(3) NULL,
        client_request_id nvarchar(80) NOT NULL
    );

    ALTER TABLE game.bets
      ADD CONSTRAINT FK_bets_round FOREIGN KEY(round_id) REFERENCES game.game_rounds(id) ON DELETE CASCADE;

    ALTER TABLE game.bets
      ADD CONSTRAINT FK_bets_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE game.bets
      ADD CONSTRAINT CK_bets_status CHECK (status IN (N'PLACED', N'SETTLED', N'CANCELED'));

    CREATE UNIQUE INDEX UX_bets_user_clientreq ON game.bets(user_id, client_request_id);
    CREATE INDEX IX_bets_round ON game.bets(round_id);
    CREATE INDEX IX_bets_user ON game.bets(user_id);
END
GO

IF OBJECT_ID('game.bet_items','U') IS NULL
BEGIN
    CREATE TABLE game.bet_items (
        id             bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_bet_items PRIMARY KEY,
        bet_id         bigint NOT NULL,
        bet_type_code  nvarchar(30) NOT NULL,
        selection_code nvarchar(50) NOT NULL,
        stake          bigint NOT NULL,
        odds           decimal(18,6) NOT NULL,
        payout         bigint NOT NULL CONSTRAINT DF_bet_items_payout DEFAULT 0,
        result_status  nvarchar(10) NOT NULL CONSTRAINT DF_bet_items_result DEFAULT N'LOSE'
    );

    ALTER TABLE game.bet_items
      ADD CONSTRAINT FK_bet_items_bet FOREIGN KEY(bet_id) REFERENCES game.bets(id) ON DELETE CASCADE;

    ALTER TABLE game.bet_items
      ADD CONSTRAINT CK_bet_items_result CHECK (result_status IN (N'WIN', N'LOSE', N'VOID'));

    CREATE INDEX IX_bet_items_bet ON game.bet_items(bet_id);
END
GO

IF OBJECT_ID('game.game_results','U') IS NULL
BEGIN
    CREATE TABLE game.game_results (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_results PRIMARY KEY,
        round_id    bigint NOT NULL,
        result_hash nvarchar(128) NOT NULL,
        rng_seed    nvarchar(128) NULL,
        created_at  datetime2(3) NOT NULL CONSTRAINT DF_game_results_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE game.game_results
      ADD CONSTRAINT FK_game_results_round FOREIGN KEY(round_id) REFERENCES game.game_rounds(id) ON DELETE CASCADE;

    CREATE UNIQUE INDEX UX_game_results_round ON game.game_results(round_id);
END
GO

IF OBJECT_ID('game.game_sessions','U') IS NULL
BEGIN
    CREATE TABLE game.game_sessions (
        id         bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_game_sessions PRIMARY KEY,
        user_id    bigint NOT NULL,
        game_id    bigint NOT NULL,
        mode       nvarchar(10) NOT NULL,
        status     nvarchar(10) NOT NULL CONSTRAINT DF_game_sessions_status DEFAULT N'STARTED',
        started_at datetime2(3) NOT NULL CONSTRAINT DF_game_sessions_started DEFAULT SYSUTCDATETIME(),
        ended_at   datetime2(3) NULL
    );

    ALTER TABLE game.game_sessions
      ADD CONSTRAINT FK_game_sessions_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE game.game_sessions
      ADD CONSTRAINT FK_game_sessions_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE;

    ALTER TABLE game.game_sessions
      ADD CONSTRAINT CK_game_sessions_mode CHECK (mode IN (N'DEMO', N'CHIP'));

    ALTER TABLE game.game_sessions
      ADD CONSTRAINT CK_game_sessions_status CHECK (status IN (N'STARTED', N'ENDED'));

    CREATE INDEX IX_game_sessions_user ON game.game_sessions(user_id, started_at DESC);
END
GO

IF OBJECT_ID('game.leaderboards','U') IS NULL
BEGIN
    CREATE TABLE game.leaderboards (
        id           bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_leaderboards PRIMARY KEY,
        scope        nvarchar(20) NOT NULL,
        game_id      bigint NULL,
        period_start date NOT NULL,
        period_end   date NOT NULL
    );

    ALTER TABLE game.leaderboards
      ADD CONSTRAINT FK_leaderboards_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE SET NULL;

    ALTER TABLE game.leaderboards
      ADD CONSTRAINT CK_leaderboards_scope CHECK (scope IN (N'DAILY', N'WEEKLY', N'MONTHLY'));

    CREATE INDEX IX_leaderboards_game_scope ON game.leaderboards(game_id, scope, period_start);
END
GO

IF OBJECT_ID('game.leaderboard_entries','U') IS NULL
BEGIN
    CREATE TABLE game.leaderboard_entries (
        leaderboard_id bigint NOT NULL,
        user_id        bigint NOT NULL,
        score          bigint NOT NULL,
        rank           int NOT NULL,
        CONSTRAINT PK_leaderboard_entries PRIMARY KEY (leaderboard_id, user_id),
        CONSTRAINT FK_leaderboard_entries_lb FOREIGN KEY(leaderboard_id) REFERENCES game.leaderboards(id) ON DELETE CASCADE,
        CONSTRAINT FK_leaderboard_entries_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE
    );

    CREATE INDEX IX_leaderboard_entries_rank ON game.leaderboard_entries(leaderboard_id, rank);
END
GO

IF OBJECT_ID('game.room_state_events','U') IS NULL
BEGIN
    CREATE TABLE game.room_state_events (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_room_state_events PRIMARY KEY,
        room_id      bigint NOT NULL,
        round_id     bigint NULL,
        event_type   nvarchar(30) NOT NULL,
        payload_json nvarchar(max) NULL,
        created_at   datetime2(3) NOT NULL CONSTRAINT DF_room_state_events_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE game.room_state_events
      ADD CONSTRAINT FK_room_state_events_room FOREIGN KEY(room_id) REFERENCES game.game_rooms(id) ON DELETE CASCADE;

    -- FIX: NO ACTION to avoid multiple cascade paths
    ALTER TABLE game.room_state_events
      ADD CONSTRAINT FK_room_state_events_round FOREIGN KEY(round_id) REFERENCES game.game_rounds(id) ON DELETE NO ACTION;

    ALTER TABLE game.room_state_events
      ADD CONSTRAINT CK_room_state_events_payload CHECK (payload_json IS NULL OR ISJSON(payload_json)=1);

    CREATE INDEX IX_room_state_events_room_time ON game.room_state_events(room_id, created_at DESC);
END
GO

/* ============================================================
   6) WALLET: BALANCES + LEDGER + HOLDS + SNAPSHOTS
   ============================================================ */

IF OBJECT_ID('wallet.wallets','U') IS NULL
BEGIN
    CREATE TABLE wallet.wallets (
        id                bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_wallets PRIMARY KEY,
        user_id            bigint NOT NULL,
        currency_code      nvarchar(10) NOT NULL CONSTRAINT DF_wallets_currency DEFAULT N'CHIP',
        available_balance  bigint NOT NULL CONSTRAINT DF_wallets_available DEFAULT 0,
        held_balance       bigint NOT NULL CONSTRAINT DF_wallets_held DEFAULT 0,
        lifetime_earned    bigint NOT NULL CONSTRAINT DF_wallets_lifetime DEFAULT 0,
        updated_at         datetime2(3) NOT NULL CONSTRAINT DF_wallets_updated DEFAULT SYSUTCDATETIME(),
        rv                 rowversion NOT NULL
    );

    ALTER TABLE wallet.wallets
      ADD CONSTRAINT FK_wallets_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    CREATE UNIQUE INDEX UX_wallets_user_currency ON wallet.wallets(user_id, currency_code);

    ALTER TABLE wallet.wallets
      ADD CONSTRAINT CK_wallets_nonneg CHECK (available_balance >= 0 AND held_balance >= 0 AND lifetime_earned >= 0);
END
GO

IF OBJECT_ID('wallet.wallet_ledger_entries','U') IS NULL
BEGIN
    CREATE TABLE wallet.wallet_ledger_entries (
        id              bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_wallet_ledger_entries PRIMARY KEY,
        wallet_id        bigint NOT NULL,
        type            nvarchar(30) NOT NULL,
        direction       nvarchar(10) NOT NULL,
        amount          bigint NOT NULL,
        ref_type        nvarchar(30) NOT NULL,
        ref_id          bigint NOT NULL,
        idempotency_key nvarchar(120) NOT NULL,
        created_at      datetime2(3) NOT NULL CONSTRAINT DF_wallet_ledger_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE wallet.wallet_ledger_entries
      ADD CONSTRAINT FK_wallet_ledger_wallet FOREIGN KEY(wallet_id) REFERENCES wallet.wallets(id) ON DELETE CASCADE;

    ALTER TABLE wallet.wallet_ledger_entries
      ADD CONSTRAINT CK_wallet_ledger_dir CHECK (direction IN (N'DEBIT', N'CREDIT'));

    ALTER TABLE wallet.wallet_ledger_entries
      ADD CONSTRAINT CK_wallet_ledger_amount CHECK (amount > 0);

    CREATE UNIQUE INDEX UX_wallet_ledger_idem ON wallet.wallet_ledger_entries(idempotency_key);
    CREATE INDEX IX_wallet_ledger_wallet_time ON wallet.wallet_ledger_entries(wallet_id, created_at DESC);
    CREATE INDEX IX_wallet_ledger_ref ON wallet.wallet_ledger_entries(ref_type, ref_id);
END
GO

IF OBJECT_ID('wallet.wallet_holds','U') IS NULL
BEGIN
    CREATE TABLE wallet.wallet_holds (
        id         bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_wallet_holds PRIMARY KEY,
        wallet_id   bigint NOT NULL,
        hold_type   nvarchar(20) NOT NULL,
        amount      bigint NOT NULL,
        status      nvarchar(20) NOT NULL CONSTRAINT DF_wallet_holds_status DEFAULT N'HELD',
        ref_type    nvarchar(30) NOT NULL,
        ref_id      bigint NOT NULL,
        created_at  datetime2(3) NOT NULL CONSTRAINT DF_wallet_holds_created DEFAULT SYSUTCDATETIME(),
        released_at datetime2(3) NULL
    );

    ALTER TABLE wallet.wallet_holds
      ADD CONSTRAINT FK_wallet_holds_wallet FOREIGN KEY(wallet_id) REFERENCES wallet.wallets(id) ON DELETE CASCADE;

    ALTER TABLE wallet.wallet_holds
      ADD CONSTRAINT CK_wallet_holds_status CHECK (status IN (N'HELD', N'RELEASED', N'CONSUMED'));

    ALTER TABLE wallet.wallet_holds
      ADD CONSTRAINT CK_wallet_holds_amount CHECK (amount > 0);

    CREATE INDEX IX_wallet_holds_wallet_status ON wallet.wallet_holds(wallet_id, status);
    CREATE INDEX IX_wallet_holds_ref ON wallet.wallet_holds(ref_type, ref_id);
END
GO

IF OBJECT_ID('wallet.balance_snapshots','U') IS NULL
BEGIN
    CREATE TABLE wallet.balance_snapshots (
        id               bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_balance_snapshots PRIMARY KEY,
        wallet_id         bigint NOT NULL,
        as_of_date        date NOT NULL,
        available_balance bigint NOT NULL,
        held_balance      bigint NOT NULL,
        created_at        datetime2(3) NOT NULL CONSTRAINT DF_balance_snapshots_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE wallet.balance_snapshots
      ADD CONSTRAINT FK_balance_snapshots_wallet FOREIGN KEY(wallet_id) REFERENCES wallet.wallets(id) ON DELETE CASCADE;

    CREATE UNIQUE INDEX UX_balance_snapshots_day ON wallet.balance_snapshots(wallet_id, as_of_date);
END
GO

/* ============================================================
   7) PAYMENT: DEPOSIT + GATEWAY CONFIG + EVENTS
   ============================================================ */

IF OBJECT_ID('payment.deposit_packages','U') IS NULL
BEGIN
    CREATE TABLE payment.deposit_packages (
        id           bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_deposit_packages PRIMARY KEY,
        code         nvarchar(50) NOT NULL,
        name         nvarchar(100) NOT NULL,
        price_amount decimal(18,2) NOT NULL,
        chip_amount  bigint NOT NULL,
        bonus_chip   bigint NOT NULL CONSTRAINT DF_deposit_packages_bonus DEFAULT 0,
        is_active    bit NOT NULL CONSTRAINT DF_deposit_packages_active DEFAULT 1,
        created_at   datetime2(3) NOT NULL CONSTRAINT DF_deposit_packages_created DEFAULT SYSUTCDATETIME()
    );
    CREATE UNIQUE INDEX UX_deposit_packages_code ON payment.deposit_packages(code);
    ALTER TABLE payment.deposit_packages
      ADD CONSTRAINT CK_deposit_packages_nonneg CHECK (price_amount >= 0 AND chip_amount > 0 AND bonus_chip >= 0);
END
GO

IF OBJECT_ID('payment.deposit_orders','U') IS NULL
BEGIN
    CREATE TABLE payment.deposit_orders (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_deposit_orders PRIMARY KEY,
        user_id      bigint NOT NULL,
        package_id   bigint NULL,
        order_code   nvarchar(60) NOT NULL,
        amount       decimal(18,2) NOT NULL,
        status       nvarchar(20) NOT NULL CONSTRAINT DF_deposit_orders_status DEFAULT N'PENDING',
        gateway      nvarchar(30) NOT NULL CONSTRAINT DF_deposit_orders_gateway DEFAULT N'VNPAY_SANDBOX',
        created_at   datetime2(3) NOT NULL CONSTRAINT DF_deposit_orders_created DEFAULT SYSUTCDATETIME(),
        completed_at datetime2(3) NULL
    );

    ALTER TABLE payment.deposit_orders
      ADD CONSTRAINT FK_deposit_orders_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE payment.deposit_orders
      ADD CONSTRAINT FK_deposit_orders_package FOREIGN KEY(package_id) REFERENCES payment.deposit_packages(id) ON DELETE SET NULL;

    CREATE UNIQUE INDEX UX_deposit_orders_code ON payment.deposit_orders(order_code);
    CREATE INDEX IX_deposit_orders_user ON payment.deposit_orders(user_id, created_at DESC);

    ALTER TABLE payment.deposit_orders
      ADD CONSTRAINT CK_deposit_orders_status CHECK (status IN (N'PENDING', N'SUCCESS', N'FAILED', N'EXPIRED'));
END
GO

IF OBJECT_ID('payment.deposit_events','U') IS NULL
BEGIN
    CREATE TABLE payment.deposit_events (
        id               bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_deposit_events PRIMARY KEY,
        deposit_order_id  bigint NOT NULL,
        event_type        nvarchar(30) NOT NULL,
        raw_payload       nvarchar(max) NOT NULL,
        signature_ok      bit NOT NULL CONSTRAINT DF_deposit_events_sig DEFAULT 0,
        created_at        datetime2(3) NOT NULL CONSTRAINT DF_deposit_events_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE payment.deposit_events
      ADD CONSTRAINT FK_deposit_events_order FOREIGN KEY(deposit_order_id) REFERENCES payment.deposit_orders(id) ON DELETE CASCADE;

    CREATE INDEX IX_deposit_events_order_time ON payment.deposit_events(deposit_order_id, created_at DESC);
END
GO

IF OBJECT_ID('payment.payment_gateway_configs','U') IS NULL
BEGIN
    CREATE TABLE payment.payment_gateway_configs (
        id            bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_payment_gateway_configs PRIMARY KEY,
        gateway        nvarchar(30) NOT NULL,
        mode           nvarchar(10) NOT NULL,
        merchant_code  nvarchar(50) NOT NULL,
        secret         nvarchar(200) NOT NULL,
        return_url     nvarchar(500) NOT NULL,
        ipn_url        nvarchar(500) NOT NULL,
        created_at     datetime2(3) NOT NULL CONSTRAINT DF_payment_gateway_configs_created DEFAULT SYSUTCDATETIME()
    );

    CREATE INDEX IX_payment_gateway_configs_gateway_mode ON payment.payment_gateway_configs(gateway, mode);
    ALTER TABLE payment.payment_gateway_configs
      ADD CONSTRAINT CK_payment_gateway_configs_mode CHECK (mode IN (N'SANDBOX', N'PROD'));
END
GO

/* ============================================================
   8) PAYMENT: WITHDRAW + PAYOUT (MOCK)
   ============================================================ */

IF OBJECT_ID('payment.withdraw_channels','U') IS NULL
BEGIN
    CREATE TABLE payment.withdraw_channels (
        id        bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_withdraw_channels PRIMARY KEY,
        code      nvarchar(30) NOT NULL,
        name      nvarchar(100) NOT NULL,
        is_active bit NOT NULL CONSTRAINT DF_withdraw_channels_active DEFAULT 1
    );
    CREATE UNIQUE INDEX UX_withdraw_channels_code ON payment.withdraw_channels(code);
END
GO

IF OBJECT_ID('payment.withdraw_requests','U') IS NULL
BEGIN
    CREATE TABLE payment.withdraw_requests (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_withdraw_requests PRIMARY KEY,
        user_id      bigint NOT NULL,
        channel_id   bigint NOT NULL,
        amount_chip  bigint NOT NULL,
        status       nvarchar(30) NOT NULL CONSTRAINT DF_withdraw_requests_status DEFAULT N'PENDING_REVIEW',
        note         nvarchar(400) NULL,
        created_at   datetime2(3) NOT NULL CONSTRAINT DF_withdraw_requests_created DEFAULT SYSUTCDATETIME(),
        decided_at   datetime2(3) NULL
    );

    ALTER TABLE payment.withdraw_requests
      ADD CONSTRAINT FK_withdraw_requests_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE payment.withdraw_requests
      ADD CONSTRAINT FK_withdraw_requests_channel FOREIGN KEY(channel_id) REFERENCES payment.withdraw_channels(id);

    ALTER TABLE payment.withdraw_requests
      ADD CONSTRAINT CK_withdraw_requests_status CHECK (status IN (N'PENDING_REVIEW', N'APPROVED', N'REJECTED', N'PAID', N'FAILED'));

    ALTER TABLE payment.withdraw_requests
      ADD CONSTRAINT CK_withdraw_requests_amount CHECK (amount_chip > 0);

    CREATE INDEX IX_withdraw_requests_user ON payment.withdraw_requests(user_id, created_at DESC);
    CREATE INDEX IX_withdraw_requests_status ON payment.withdraw_requests(status, created_at DESC);
END
GO

IF OBJECT_ID('payment.payout_jobs','U') IS NULL
BEGIN
    CREATE TABLE payment.payout_jobs (
        id                  bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_payout_jobs PRIMARY KEY,
        withdraw_request_id  bigint NOT NULL,
        provider             nvarchar(20) NOT NULL CONSTRAINT DF_payout_jobs_provider DEFAULT N'MOCK',
        status               nvarchar(20) NOT NULL CONSTRAINT DF_payout_jobs_status DEFAULT N'CREATED',
        requested_at         datetime2(3) NULL,
        completed_at         datetime2(3) NULL
    );

    ALTER TABLE payment.payout_jobs
      ADD CONSTRAINT FK_payout_jobs_withdraw FOREIGN KEY(withdraw_request_id) REFERENCES payment.withdraw_requests(id) ON DELETE CASCADE;

    ALTER TABLE payment.payout_jobs
      ADD CONSTRAINT CK_payout_jobs_status CHECK (status IN (N'CREATED', N'SENT', N'PAID', N'FAILED'));

    CREATE UNIQUE INDEX UX_payout_jobs_withdraw ON payment.payout_jobs(withdraw_request_id);
END
GO

IF OBJECT_ID('payment.payout_events','U') IS NULL
BEGIN
    CREATE TABLE payment.payout_events (
        id            bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_payout_events PRIMARY KEY,
        payout_job_id  bigint NOT NULL,
        event_type     nvarchar(30) NOT NULL,
        raw_payload    nvarchar(max) NOT NULL,
        created_at     datetime2(3) NOT NULL CONSTRAINT DF_payout_events_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE payment.payout_events
      ADD CONSTRAINT FK_payout_events_job FOREIGN KEY(payout_job_id) REFERENCES payment.payout_jobs(id) ON DELETE CASCADE;

    CREATE INDEX IX_payout_events_job_time ON payment.payout_events(payout_job_id, created_at DESC);
END
GO

/* ============================================================
   9) PROMO / MISSIONS / VIP
   ============================================================ */

IF OBJECT_ID('promo.promotions','U') IS NULL
BEGIN
    CREATE TABLE promo.promotions (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_promotions PRIMARY KEY,
        code        nvarchar(50) NOT NULL,
        name        nvarchar(150) NOT NULL,
        thumbnail_url nvarchar(500) NULL,
        banner_url    nvarchar(500) NULL,
        start_at    datetime2(3) NOT NULL,
        end_at      datetime2(3) NOT NULL,
        is_active   bit NOT NULL CONSTRAINT DF_promotions_active DEFAULT 1,
        description nvarchar(max) NULL
    );
    CREATE UNIQUE INDEX UX_promotions_code ON promo.promotions(code);
END
GO

/* --- Added 2026-01-18: image columns for promotions (safe rerun) --- */
IF COL_LENGTH('promo.promotions','thumbnail_url') IS NULL
    ALTER TABLE promo.promotions ADD thumbnail_url nvarchar(500) NULL;
IF COL_LENGTH('promo.promotions','banner_url') IS NULL
    ALTER TABLE promo.promotions ADD banner_url nvarchar(500) NULL;
GO


IF OBJECT_ID('promo.promotion_rules','U') IS NULL
BEGIN
    CREATE TABLE promo.promotion_rules (
        id                  bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_promotion_rules PRIMARY KEY,
        promotion_id        bigint NOT NULL,
        rule_type           nvarchar(30) NOT NULL,
        params_json         nvarchar(max) NOT NULL,
        max_claims_per_user int NOT NULL CONSTRAINT DF_promotion_rules_max DEFAULT 1
    );

    ALTER TABLE promo.promotion_rules
      ADD CONSTRAINT FK_promotion_rules_promo FOREIGN KEY(promotion_id) REFERENCES promo.promotions(id) ON DELETE CASCADE;

    ALTER TABLE promo.promotion_rules
      ADD CONSTRAINT CK_promotion_rules_json CHECK (ISJSON(params_json)=1);

    CREATE INDEX IX_promotion_rules_promo ON promo.promotion_rules(promotion_id);
END
GO

IF OBJECT_ID('promo.promotion_claims','U') IS NULL
BEGIN
    CREATE TABLE promo.promotion_claims (
        id           bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_promotion_claims PRIMARY KEY,
        promotion_id  bigint NOT NULL,
        user_id       bigint NOT NULL,
        claim_at      datetime2(3) NOT NULL CONSTRAINT DF_promotion_claims_claim DEFAULT SYSUTCDATETIME(),
        granted_chip  bigint NOT NULL,
        ref_type      nvarchar(30) NULL,
        ref_id        bigint NULL
    );

    ALTER TABLE promo.promotion_claims
      ADD CONSTRAINT FK_promotion_claims_promo FOREIGN KEY(promotion_id) REFERENCES promo.promotions(id) ON DELETE CASCADE;

    ALTER TABLE promo.promotion_claims
      ADD CONSTRAINT FK_promotion_claims_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE promo.promotion_claims
      ADD CONSTRAINT CK_promotion_claims_chip CHECK (granted_chip >= 0);

    CREATE INDEX IX_promotion_claims_user ON promo.promotion_claims(user_id, claim_at DESC);
END
GO

IF OBJECT_ID('promo.missions','U') IS NULL
BEGIN
    CREATE TABLE promo.missions (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_missions PRIMARY KEY,
        code        nvarchar(50) NOT NULL,
        name        nvarchar(150) NOT NULL,
        thumbnail_url nvarchar(500) NULL,
        banner_url    nvarchar(500) NULL,
        period      nvarchar(10) NOT NULL,
        target_json nvarchar(max) NOT NULL,
        reward_chip bigint NOT NULL,
        is_active   bit NOT NULL CONSTRAINT DF_missions_active DEFAULT 1
    );
    CREATE UNIQUE INDEX UX_missions_code ON promo.missions(code);
    ALTER TABLE promo.missions ADD CONSTRAINT CK_missions_period CHECK (period IN (N'DAILY', N'WEEKLY'));
    ALTER TABLE promo.missions ADD CONSTRAINT CK_missions_target_json CHECK (ISJSON(target_json)=1);
END
GO

IF OBJECT_ID('promo.mission_progress','U') IS NULL
BEGIN
    CREATE TABLE promo.mission_progress (
        id           bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_mission_progress PRIMARY KEY,
        mission_id    bigint NOT NULL,
        user_id       bigint NOT NULL,
        progress_json nvarchar(max) NOT NULL,
        status        nvarchar(15) NOT NULL CONSTRAINT DF_mission_progress_status DEFAULT N'IN_PROGRESS',
        updated_at    datetime2(3) NOT NULL CONSTRAINT DF_mission_progress_updated DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE promo.mission_progress
      ADD CONSTRAINT FK_mission_progress_mission FOREIGN KEY(mission_id) REFERENCES promo.missions(id) ON DELETE CASCADE;

    ALTER TABLE promo.mission_progress
      ADD CONSTRAINT FK_mission_progress_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE promo.mission_progress
      ADD CONSTRAINT CK_mission_progress_status CHECK (status IN (N'IN_PROGRESS', N'COMPLETED', N'CLAIMED'));

    ALTER TABLE promo.mission_progress
      ADD CONSTRAINT CK_mission_progress_json CHECK (ISJSON(progress_json)=1);

    CREATE UNIQUE INDEX UX_mission_progress_unique ON promo.mission_progress(mission_id, user_id);
END
GO

IF OBJECT_ID('promo.vip_tiers','U') IS NULL
BEGIN
    CREATE TABLE promo.vip_tiers (
        id            bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_vip_tiers PRIMARY KEY,
        code          nvarchar(30) NOT NULL,
        name          nvarchar(100) NOT NULL,
        min_points    bigint NOT NULL,
        benefits_json nvarchar(max) NOT NULL
    );
    CREATE UNIQUE INDEX UX_vip_tiers_code ON promo.vip_tiers(code);
    ALTER TABLE promo.vip_tiers ADD CONSTRAINT CK_vip_tiers_json CHECK (ISJSON(benefits_json)=1);
END
GO

IF OBJECT_ID('promo.user_vip','U') IS NULL
BEGIN
    CREATE TABLE promo.user_vip (
        user_id     bigint NOT NULL CONSTRAINT PK_user_vip PRIMARY KEY,
        vip_tier_id bigint NOT NULL,
        vip_points  bigint NOT NULL CONSTRAINT DF_user_vip_points DEFAULT 0,
        updated_at  datetime2(3) NOT NULL CONSTRAINT DF_user_vip_updated DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE promo.user_vip
      ADD CONSTRAINT FK_user_vip_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE promo.user_vip
      ADD CONSTRAINT FK_user_vip_tier FOREIGN KEY(vip_tier_id) REFERENCES promo.vip_tiers(id);

    ALTER TABLE promo.user_vip
      ADD CONSTRAINT CK_user_vip_points CHECK (vip_points >= 0);
END
GO

/* ============================================================
   10) SUPPORT: FAQ + TICKETS + NOTIFICATIONS
   ============================================================ */

IF OBJECT_ID('support.faqs','U') IS NULL
BEGIN
    CREATE TABLE support.faqs (
        id            bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_faqs PRIMARY KEY,
        category      nvarchar(50) NOT NULL,
        question      nvarchar(400) NOT NULL,
        answer        nvarchar(max) NOT NULL,
        is_active     bit NOT NULL CONSTRAINT DF_faqs_active DEFAULT 1,
        display_order int NOT NULL CONSTRAINT DF_faqs_order DEFAULT 0
    );
    CREATE INDEX IX_faqs_cat_order ON support.faqs(category, display_order);
END
GO

IF OBJECT_ID('support.support_tickets','U') IS NULL
BEGIN
    CREATE TABLE support.support_tickets (
        id         bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_support_tickets PRIMARY KEY,
        user_id     bigint NOT NULL,
        category    nvarchar(50) NOT NULL,
        subject     nvarchar(200) NOT NULL,
        status      nvarchar(20) NOT NULL CONSTRAINT DF_support_tickets_status DEFAULT N'OPEN',
        priority    nvarchar(10) NOT NULL CONSTRAINT DF_support_tickets_priority DEFAULT N'LOW',
        created_at  datetime2(3) NOT NULL CONSTRAINT DF_support_tickets_created DEFAULT SYSUTCDATETIME(),
        closed_at   datetime2(3) NULL
    );

    ALTER TABLE support.support_tickets
      ADD CONSTRAINT FK_support_tickets_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE support.support_tickets
      ADD CONSTRAINT CK_support_tickets_status CHECK (status IN (N'OPEN', N'IN_PROGRESS', N'RESOLVED'));

    ALTER TABLE support.support_tickets
      ADD CONSTRAINT CK_support_tickets_priority CHECK (priority IN (N'LOW', N'MED', N'HIGH'));

    CREATE INDEX IX_support_tickets_user ON support.support_tickets(user_id, created_at DESC);
END
GO

IF OBJECT_ID('support.ticket_messages','U') IS NULL
BEGIN
    CREATE TABLE support.ticket_messages (
        id         bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_ticket_messages PRIMARY KEY,
        ticket_id   bigint NOT NULL,
        sender_type nvarchar(10) NOT NULL,
        message     nvarchar(max) NOT NULL,
        created_at  datetime2(3) NOT NULL CONSTRAINT DF_ticket_messages_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE support.ticket_messages
      ADD CONSTRAINT FK_ticket_messages_ticket FOREIGN KEY(ticket_id) REFERENCES support.support_tickets(id) ON DELETE CASCADE;

    ALTER TABLE support.ticket_messages
      ADD CONSTRAINT CK_ticket_messages_sender CHECK (sender_type IN (N'USER', N'ADMIN'));

    CREATE INDEX IX_ticket_messages_ticket_time ON support.ticket_messages(ticket_id, created_at ASC);
END
GO

IF OBJECT_ID('support.ticket_attachments','U') IS NULL
BEGIN
    CREATE TABLE support.ticket_attachments (
        id        bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_ticket_attachments PRIMARY KEY,
        ticket_id  bigint NOT NULL,
        file_url   nvarchar(500) NOT NULL,
        created_at datetime2(3) NOT NULL CONSTRAINT DF_ticket_attachments_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE support.ticket_attachments
      ADD CONSTRAINT FK_ticket_attachments_ticket FOREIGN KEY(ticket_id) REFERENCES support.support_tickets(id) ON DELETE CASCADE;

    CREATE INDEX IX_ticket_attachments_ticket ON support.ticket_attachments(ticket_id);
END
GO

IF OBJECT_ID('support.notifications','U') IS NULL
BEGIN
    CREATE TABLE support.notifications (
        id           bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_notifications PRIMARY KEY,
        type         nvarchar(50) NOT NULL,
        title        nvarchar(200) NOT NULL,
        body         nvarchar(max) NOT NULL,
        payload_json nvarchar(max) NULL,
        created_at   datetime2(3) NOT NULL CONSTRAINT DF_notifications_created DEFAULT SYSUTCDATETIME()
    );
    ALTER TABLE support.notifications
      ADD CONSTRAINT CK_notifications_payload CHECK (payload_json IS NULL OR ISJSON(payload_json)=1);
END
GO

IF OBJECT_ID('support.notification_receipts','U') IS NULL
BEGIN
    CREATE TABLE support.notification_receipts (
        notification_id bigint NOT NULL,
        user_id         bigint NOT NULL,
        is_read         bit NOT NULL CONSTRAINT DF_notification_receipts_read DEFAULT 0,
        read_at         datetime2(3) NULL,
        CONSTRAINT PK_notification_receipts PRIMARY KEY(notification_id, user_id),
        CONSTRAINT FK_notification_receipts_notification FOREIGN KEY(notification_id) REFERENCES support.notifications(id) ON DELETE CASCADE,
        CONSTRAINT FK_notification_receipts_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE
    );
END
GO

IF OBJECT_ID('support.device_tokens','U') IS NULL
BEGIN
    CREATE TABLE support.device_tokens (
        id         bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_device_tokens PRIMARY KEY,
        user_id     bigint NOT NULL,
        platform    nvarchar(10) NOT NULL,
        token       nvarchar(300) NOT NULL,
        created_at  datetime2(3) NOT NULL CONSTRAINT DF_device_tokens_created DEFAULT SYSUTCDATETIME(),
        revoked_at  datetime2(3) NULL
    );

    ALTER TABLE support.device_tokens
      ADD CONSTRAINT FK_device_tokens_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE support.device_tokens
      ADD CONSTRAINT CK_device_tokens_platform CHECK (platform IN (N'ANDROID', N'IOS'));

    CREATE UNIQUE INDEX UX_device_tokens_token ON support.device_tokens(token);
    CREATE INDEX IX_device_tokens_user ON support.device_tokens(user_id);
END
GO

/* ============================================================
   11) ADMIN / RISK / AUDIT
   ============================================================ */

IF OBJECT_ID('admin.audit_logs','U') IS NULL
BEGIN
    CREATE TABLE admin.audit_logs (
        id            bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_audit_logs PRIMARY KEY,
        actor_user_id bigint NOT NULL,
        actor_role    nvarchar(50) NOT NULL,
        action        nvarchar(80) NOT NULL,
        target_type   nvarchar(50) NOT NULL,
        target_id     bigint NOT NULL,
        meta_json     nvarchar(max) NULL,
        created_at    datetime2(3) NOT NULL CONSTRAINT DF_audit_logs_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE admin.audit_logs
      ADD CONSTRAINT FK_audit_logs_actor FOREIGN KEY(actor_user_id) REFERENCES core.users(id) ON DELETE NO ACTION;

    ALTER TABLE admin.audit_logs
      ADD CONSTRAINT CK_audit_logs_meta CHECK (meta_json IS NULL OR ISJSON(meta_json)=1);

    CREATE INDEX IX_audit_logs_time ON admin.audit_logs(created_at DESC);
    CREATE INDEX IX_audit_logs_actor ON admin.audit_logs(actor_user_id, created_at DESC);
END
GO

IF OBJECT_ID('admin.admin_actions','U') IS NULL
BEGIN
    CREATE TABLE admin.admin_actions (
        id            bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_admin_actions PRIMARY KEY,
        admin_user_id bigint NOT NULL,
        action_type   nvarchar(80) NOT NULL,
        target_type   nvarchar(50) NOT NULL,
        target_id     bigint NOT NULL,
        reason        nvarchar(400) NOT NULL,
        created_at    datetime2(3) NOT NULL CONSTRAINT DF_admin_actions_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE admin.admin_actions
      ADD CONSTRAINT FK_admin_actions_admin FOREIGN KEY(admin_user_id) REFERENCES core.users(id) ON DELETE NO ACTION;

    CREATE INDEX IX_admin_actions_admin_time ON admin.admin_actions(admin_user_id, created_at DESC);
END
GO

IF OBJECT_ID('risk.risk_rules','U') IS NULL
BEGIN
    CREATE TABLE risk.risk_rules (
        id          bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_risk_rules PRIMARY KEY,
        code        nvarchar(50) NOT NULL,
        name        nvarchar(150) NOT NULL,
        thumbnail_url nvarchar(500) NULL,
        banner_url    nvarchar(500) NULL,
        params_json nvarchar(max) NOT NULL,
        is_active   bit NOT NULL CONSTRAINT DF_risk_rules_active DEFAULT 1
    );
    CREATE UNIQUE INDEX UX_risk_rules_code ON risk.risk_rules(code);
    ALTER TABLE risk.risk_rules ADD CONSTRAINT CK_risk_rules_json CHECK (ISJSON(params_json)=1);
END
GO

IF OBJECT_ID('risk.risk_events','U') IS NULL
BEGIN
    CREATE TABLE risk.risk_events (
        id         bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_risk_events PRIMARY KEY,
        user_id     bigint NOT NULL,
        rule_id     bigint NOT NULL,
        severity    nvarchar(10) NOT NULL,
        status      nvarchar(10) NOT NULL CONSTRAINT DF_risk_events_status DEFAULT N'OPEN',
        meta_json   nvarchar(max) NULL,
        created_at  datetime2(3) NOT NULL CONSTRAINT DF_risk_events_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE risk.risk_events
      ADD CONSTRAINT FK_risk_events_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE risk.risk_events
      ADD CONSTRAINT FK_risk_events_rule FOREIGN KEY(rule_id) REFERENCES risk.risk_rules(id) ON DELETE NO ACTION;

    ALTER TABLE risk.risk_events
      ADD CONSTRAINT CK_risk_events_severity CHECK (severity IN (N'LOW', N'MED', N'HIGH'));

    ALTER TABLE risk.risk_events
      ADD CONSTRAINT CK_risk_events_status CHECK (status IN (N'OPEN', N'ACK', N'RESOLVED'));

    ALTER TABLE risk.risk_events
      ADD CONSTRAINT CK_risk_events_meta CHECK (meta_json IS NULL OR ISJSON(meta_json)=1);

    CREATE INDEX IX_risk_events_user_time ON risk.risk_events(user_id, created_at DESC);
END
GO

IF OBJECT_ID('risk.risk_cases','U') IS NULL
BEGIN
    CREATE TABLE risk.risk_cases (
        id               bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_risk_cases PRIMARY KEY,
        risk_event_id     bigint NOT NULL,
        assigned_admin_id bigint NULL,
        status            nvarchar(15) NOT NULL CONSTRAINT DF_risk_cases_status DEFAULT N'OPEN',
        resolution        nvarchar(500) NULL,
        closed_at         datetime2(3) NULL
    );

    ALTER TABLE risk.risk_cases
      ADD CONSTRAINT FK_risk_cases_event FOREIGN KEY(risk_event_id) REFERENCES risk.risk_events(id) ON DELETE CASCADE;

    -- FIX: NO ACTION to avoid multiple cascade paths
    ALTER TABLE risk.risk_cases
      ADD CONSTRAINT FK_risk_cases_admin FOREIGN KEY(assigned_admin_id) REFERENCES core.users(id) ON DELETE NO ACTION;

    ALTER TABLE risk.risk_cases
      ADD CONSTRAINT CK_risk_cases_status CHECK (status IN (N'OPEN', N'IN_PROGRESS', N'CLOSED'));

    CREATE UNIQUE INDEX UX_risk_cases_event ON risk.risk_cases(risk_event_id);
END
GO

/* ============================================================
   12) JACKPOT (SLOTS)
   ============================================================ */

IF OBJECT_ID('game.jackpot_pools','U') IS NULL
BEGIN
    CREATE TABLE game.jackpot_pools (
        id                bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_jackpot_pools PRIMARY KEY,
        game_id            bigint NOT NULL,
        pool_balance       bigint NOT NULL CONSTRAINT DF_jackpot_pool_balance DEFAULT 0,
        contribution_rate  decimal(18,6) NOT NULL CONSTRAINT DF_jackpot_contrib DEFAULT 0.010000,
        last_won_at        datetime2(3) NULL,
        updated_at         datetime2(3) NOT NULL CONSTRAINT DF_jackpot_updated DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE game.jackpot_pools
      ADD CONSTRAINT FK_jackpot_pools_game FOREIGN KEY(game_id) REFERENCES game.games(id) ON DELETE CASCADE;

    ALTER TABLE game.jackpot_pools
      ADD CONSTRAINT CK_jackpot_pools_nonneg CHECK (pool_balance >= 0 AND contribution_rate >= 0);

    CREATE UNIQUE INDEX UX_jackpot_pools_game ON game.jackpot_pools(game_id);
END
GO

IF OBJECT_ID('game.jackpot_wins','U') IS NULL
BEGIN
    CREATE TABLE game.jackpot_wins (
        id         bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_jackpot_wins PRIMARY KEY,
        round_id   bigint NOT NULL,
        user_id    bigint NOT NULL,
        amount     bigint NOT NULL,
        created_at datetime2(3) NOT NULL CONSTRAINT DF_jackpot_wins_created DEFAULT SYSUTCDATETIME()
    );

    ALTER TABLE game.jackpot_wins
      ADD CONSTRAINT FK_jackpot_wins_round FOREIGN KEY(round_id) REFERENCES game.game_rounds(id) ON DELETE CASCADE;

    ALTER TABLE game.jackpot_wins
      ADD CONSTRAINT FK_jackpot_wins_user FOREIGN KEY(user_id) REFERENCES core.users(id) ON DELETE CASCADE;

    ALTER TABLE game.jackpot_wins
      ADD CONSTRAINT CK_jackpot_wins_amount CHECK (amount > 0);

    CREATE INDEX IX_jackpot_wins_user_time ON game.jackpot_wins(user_id, created_at DESC);
END
GO

/* ============================================================
   13) STORED PROCEDURES (WALLET + PAYMENT)
   ============================================================ */

CREATE OR ALTER PROCEDURE wallet.sp_wallet_create_for_user
    @UserId bigint
AS
BEGIN
    SET NOCOUNT ON;
    BEGIN TRAN;

    IF NOT EXISTS (SELECT 1 FROM wallet.wallets WITH (UPDLOCK, HOLDLOCK) WHERE user_id=@UserId AND currency_code=N'CHIP')
    BEGIN
        INSERT INTO wallet.wallets(user_id, currency_code, available_balance, held_balance, lifetime_earned)
        VALUES (@UserId, N'CHIP', 0, 0, 0);
    END

    COMMIT;
END
GO

CREATE OR ALTER PROCEDURE wallet.sp_wallet_apply_ledger
    @WalletId bigint,
    @Type nvarchar(30),
    @Direction nvarchar(10),
    @Amount bigint,
    @RefType nvarchar(30),
    @RefId bigint,
    @IdempotencyKey nvarchar(120)
AS
BEGIN
    SET NOCOUNT ON;

    IF @Amount IS NULL OR @Amount <= 0
        THROW 50001, 'Amount must be > 0', 1;

    IF @Direction NOT IN (N'DEBIT', N'CREDIT')
        THROW 50002, 'Direction must be DEBIT or CREDIT', 1;

    BEGIN TRAN;

    IF EXISTS (SELECT 1 FROM wallet.wallet_ledger_entries WITH (UPDLOCK, HOLDLOCK) WHERE idempotency_key=@IdempotencyKey)
    BEGIN
        COMMIT;
        RETURN;
    END

    DECLARE @avail bigint;

    SELECT @avail=available_balance
    FROM wallet.wallets WITH (UPDLOCK, HOLDLOCK)
    WHERE id=@WalletId;

    IF @avail IS NULL
        THROW 50003, 'Wallet not found', 1;

    IF @Direction=N'DEBIT'
    BEGIN
        IF @avail < @Amount
            THROW 50004, 'Insufficient balance', 1;

        UPDATE wallet.wallets
          SET available_balance = available_balance - @Amount,
              updated_at = SYSUTCDATETIME()
        WHERE id=@WalletId;
    END
    ELSE
    BEGIN
        UPDATE wallet.wallets
          SET available_balance = available_balance + @Amount,
              lifetime_earned = lifetime_earned + CASE WHEN @Type IN (N'WIN', N'DEPOSIT', N'BONUS') THEN @Amount ELSE 0 END,
              updated_at = SYSUTCDATETIME()
        WHERE id=@WalletId;
    END

    INSERT INTO wallet.wallet_ledger_entries(wallet_id, type, direction, amount, ref_type, ref_id, idempotency_key)
    VALUES (@WalletId, @Type, @Direction, @Amount, @RefType, @RefId, @IdempotencyKey);

    COMMIT;
END
GO

CREATE OR ALTER PROCEDURE payment.sp_deposit_mark_success_and_credit
    @OrderCode nvarchar(60),
    @IdempotencyKey nvarchar(120)
AS
BEGIN
    SET NOCOUNT ON;
    BEGIN TRAN;

    DECLARE @orderId bigint, @userId bigint, @pkgId bigint, @status nvarchar(20), @walletId bigint;
    DECLARE @chip bigint=0, @bonus bigint=0;

    SELECT @orderId=id, @userId=user_id, @pkgId=package_id, @status=status
    FROM payment.deposit_orders WITH (UPDLOCK, HOLDLOCK)
    WHERE order_code=@OrderCode;

    IF @orderId IS NULL
        THROW 51001, 'Deposit order not found', 1;

    IF @status = N'SUCCESS'
    BEGIN
        COMMIT;
        RETURN;
    END

    IF EXISTS (SELECT 1 FROM wallet.wallet_ledger_entries WITH (UPDLOCK, HOLDLOCK) WHERE idempotency_key=@IdempotencyKey)
    BEGIN
        UPDATE payment.deposit_orders
          SET status=N'SUCCESS', completed_at=SYSUTCDATETIME()
        WHERE id=@orderId;

        COMMIT;
        RETURN;
    END

    SELECT @chip=chip_amount, @bonus=bonus_chip
    FROM payment.deposit_packages
    WHERE id=@pkgId;

    IF @chip IS NULL SET @chip = 0;
    IF @bonus IS NULL SET @bonus = 0;

    EXEC wallet.sp_wallet_create_for_user @UserId=@userId;

    SELECT @walletId=id
    FROM wallet.wallets WITH (UPDLOCK, HOLDLOCK)
    WHERE user_id=@userId AND currency_code=N'CHIP';

    IF @walletId IS NULL
        THROW 51002, 'Wallet not found/created', 1;

    DECLARE @totalChip bigint = @chip + @bonus;

    IF @totalChip <= 0
        THROW 51003, 'Deposit package chip is invalid', 1;

    EXEC wallet.sp_wallet_apply_ledger
        @WalletId=@walletId,
        @Type=N'DEPOSIT',
        @Direction=N'CREDIT',
        @Amount=@totalChip,
        @RefType=N'DEPOSIT_ORDER',
        @RefId=@orderId,
        @IdempotencyKey=@IdempotencyKey;

    UPDATE payment.deposit_orders
      SET status=N'SUCCESS', completed_at=SYSUTCDATETIME()
    WHERE id=@orderId;

    COMMIT;
END
GO

/* ============================================================
   14) SEED DATA (MINIMAL DEMO)
   ============================================================ */
BEGIN TRAN;

IF NOT EXISTS (SELECT 1 FROM core.roles WHERE code=N'PLAYER')
BEGIN
    INSERT INTO core.roles(code, name) VALUES
    (N'PLAYER', N'Player'),
    (N'FINANCE_ADMIN', N'Finance Admin'),
    (N'SYS_ADMIN', N'System Admin');
END

IF NOT EXISTS (SELECT 1 FROM game.game_types WHERE code=N'BACCARAT')
BEGIN
    INSERT INTO game.game_types(code, name, description) VALUES
    (N'BACCARAT', N'Baccarat', N'Room-based baccarat engine (simulation)'),
    (N'TAIXIU', N'Tài Xỉu (Sic Bo)', N'Round-based dice engine (simulation)'),
    (N'SLOTS_MAHJONG', N'Slots - Đường mạt chược', N'Slot machine engine with optional jackpot (simulation)');
END

IF NOT EXISTS (SELECT 1 FROM game.game_categories WHERE code=N'CASINO')
BEGIN
    INSERT INTO game.game_categories(code, name, display_order) VALUES
    (N'CASINO', N'Casino', 1),
    (N'SLOTS',  N'Slots',  2),
    (N'CARD',   N'Game bài',3);
END

-- Seed default category images (optional)
UPDATE game.game_categories
SET icon_url = COALESCE(icon_url,
    CASE code
        WHEN N'CASINO' THEN N'/client/img/cat/casino.png'
        WHEN N'SLOTS'  THEN N'/client/img/cat/slots.png'
        WHEN N'CARD'   THEN N'/client/img/cat/card.png'
        ELSE N'/client/img/cat/default.png'
    END),
    banner_url = COALESCE(banner_url,
    CASE code
        WHEN N'CASINO' THEN N'/client/img/banner/casino.jpg'
        WHEN N'SLOTS'  THEN N'/client/img/banner/slots.jpg'
        WHEN N'CARD'   THEN N'/client/img/banner/card.jpg'
        ELSE NULL
    END)
WHERE icon_url IS NULL OR banner_url IS NULL;

IF NOT EXISTS (SELECT 1 FROM game.game_providers WHERE code=N'INTERNAL')
BEGIN
    INSERT INTO game.game_providers(code, name, website, logo_url, banner_url) VALUES
    (N'INTERNAL', N'Internal Lobby', NULL, N'/client/img/providers/internal.png', N'/client/img/providers/internal-banner.jpg');
END

IF NOT EXISTS (SELECT 1 FROM game.game_tags WHERE code=N'HOT')
BEGIN
    INSERT INTO game.game_tags(code, name) VALUES
    (N'HOT', N'Hot'),
    (N'NEW', N'New'),
    (N'JACKPOT', N'Jackpot');
END

IF NOT EXISTS (SELECT 1 FROM payment.withdraw_channels WHERE code=N'BANK')
BEGIN
    INSERT INTO payment.withdraw_channels(code, name, is_active) VALUES
    (N'BANK',   N'Bank (mock)', 1),
    (N'EWALLET',N'E-Wallet (mock)', 1),
    (N'USDT',   N'USDT (mock)', 0);
END

IF NOT EXISTS (SELECT 1 FROM payment.deposit_packages WHERE code=N'PKG_100K')
BEGIN
    INSERT INTO payment.deposit_packages(code, name, price_amount, chip_amount, bonus_chip, is_active) VALUES
    (N'PKG_100K', N'Gói 100K', 100000.00, 10000, 0, 1),
    (N'PKG_200K', N'Gói 200K', 200000.00, 21000, 1000, 1),
    (N'PKG_500K', N'Gói 500K', 500000.00, 55000, 5000, 1);
END

IF NOT EXISTS (SELECT 1 FROM promo.vip_tiers WHERE code=N'BRONZE')
BEGIN
    INSERT INTO promo.vip_tiers(code, name, min_points, benefits_json) VALUES
    (N'BRONZE', N'Bronze', 0,   N'{"withdrawDailyLimit":10000,"bonusRate":0.00}'),
    (N'SILVER', N'Silver',1000,N'{"withdrawDailyLimit":30000,"bonusRate":0.01}'),
    (N'GOLD',   N'Gold',  5000,N'{"withdrawDailyLimit":80000,"bonusRate":0.02}'),
    (N'PLATINUM',N'Platinum',20000,N'{"withdrawDailyLimit":200000,"bonusRate":0.03}');
END

IF NOT EXISTS (SELECT 1 FROM risk.risk_rules WHERE code=N'WITHDRAW_DAILY_LIMIT')
BEGIN
    INSERT INTO risk.risk_rules(code, name, params_json, is_active) VALUES
    (N'WITHDRAW_DAILY_LIMIT', N'Withdraw daily limit exceeded', N'{"thresholdChip":100000}', 1),
    (N'LOGIN_FAIL_BURST', N'Many login failures', N'{"count":5,"windowMin":10}', 1);
END

DECLARE @catCasino bigint = (SELECT TOP 1 id FROM game.game_categories WHERE code=N'CASINO');
DECLARE @catSlots  bigint = (SELECT TOP 1 id FROM game.game_categories WHERE code=N'SLOTS');
DECLARE @provInternal bigint = (SELECT TOP 1 id FROM game.game_providers WHERE code=N'INTERNAL');

DECLARE @typeBaccarat bigint = (SELECT TOP 1 id FROM game.game_types WHERE code=N'BACCARAT');
DECLARE @typeTaixiu   bigint = (SELECT TOP 1 id FROM game.game_types WHERE code=N'TAIXIU');
DECLARE @typeSlots    bigint = (SELECT TOP 1 id FROM game.game_types WHERE code=N'SLOTS_MAHJONG');

IF NOT EXISTS (SELECT 1 FROM game.games WHERE code=N'BACCARAT_01')
BEGIN
    INSERT INTO game.games(code, name, category_id, provider_id, game_type_id, status, min_bet, max_bet, has_demo)
    VALUES
    (N'BACCARAT_01', N'Baccarat - Table Lobby', @catCasino, @provInternal, @typeBaccarat, N'ACTIVE', 10, 100000, 1),
    (N'TAIXIU_01',   N'Tài Xỉu',                 @catCasino, @provInternal, @typeTaixiu,   N'ACTIVE', 10, 50000,  1),
    (N'SLOTS_MJ_01', N'Nổ hũ - Đường mạt chược', @catSlots,  @provInternal, @typeSlots,    N'ACTIVE', 10, 20000,  1);
END



/* =========================
   ADD GAME: QC_01 (Quyết Chiến) - 3600 WAYS RNG
   ========================= */
IF NOT EXISTS (SELECT 1 FROM game.game_types WHERE code=N'SLOTS_QC')
BEGIN
    INSERT INTO game.game_types(code, name, description) VALUES
    (N'SLOTS_QC', N'Slots - Quyết chiến', N'RNG slot engine - 3600 ways + cascade + free spins (simulation)');
END

DECLARE @typeQc bigint = (SELECT TOP 1 id FROM game.game_types WHERE code=N'SLOTS_QC');

IF NOT EXISTS (SELECT 1 FROM game.games WHERE code=N'QC_01')
BEGIN
    INSERT INTO game.games(code, name, category_id, provider_id, game_type_id, status, min_bet, max_bet, has_demo)
    VALUES
    (N'QC_01', N'Quyết chiến - 3600 ways', @catSlots, @provInternal, @typeQc, N'ACTIVE', 10, 20000, 1);
END

-- Seed default game images (optional)
UPDATE g
SET thumbnail_url = COALESCE(g.thumbnail_url,
    CASE g.code
        WHEN N'BACCARAT_01' THEN N'/client/img/games/baccarat.jpg'
        WHEN N'TAIXIU_01'   THEN N'/client/img/games/taixiu.jpg'
        WHEN N'SLOTS_MJ_01' THEN N'/client/img/games/slots-mj.jpg'
        WHEN N'QC_01'       THEN N'/client/img/games/quyet-chien.jpg'
        ELSE N'/client/img/games/default.jpg'
    END),
    banner_url = COALESCE(g.banner_url,
    CASE g.code
        WHEN N'BACCARAT_01' THEN N'/client/img/banner/baccarat.jpg'
        WHEN N'TAIXIU_01'   THEN N'/client/img/banner/taixiu.jpg'
        WHEN N'SLOTS_MJ_01' THEN N'/client/img/banner/slots.jpg'
        ELSE NULL
    END)
FROM game.games g
WHERE g.thumbnail_url IS NULL OR g.banner_url IS NULL;

-- Also seed game_assets rows from the main columns (optional)
IF OBJECT_ID('game.game_assets','U') IS NOT NULL
BEGIN
    INSERT INTO game.game_assets(game_id, type, url, sort_order)
    SELECT g.id, N'THUMBNAIL', g.thumbnail_url, 0
    FROM game.games g
    WHERE g.thumbnail_url IS NOT NULL
      AND NOT EXISTS (SELECT 1 FROM game.game_assets a WHERE a.game_id=g.id AND a.type=N'THUMBNAIL');

    INSERT INTO game.game_assets(game_id, type, url, sort_order)
    SELECT g.id, N'BANNER', g.banner_url, 0
    FROM game.games g
    WHERE g.banner_url IS NOT NULL
      AND NOT EXISTS (SELECT 1 FROM game.game_assets a WHERE a.game_id=g.id AND a.type=N'BANNER');
END


DECLARE @gameBac bigint = (SELECT TOP 1 id FROM game.games WHERE code=N'BACCARAT_01');
DECLARE @gSlots  bigint = (SELECT TOP 1 id FROM game.games WHERE code=N'SLOTS_MJ_01');

DECLARE @gQc     bigint = (SELECT TOP 1 id FROM game.games WHERE code=N'QC_01');

-- Tag QC as NEW (optional)
DECLARE @tagNew bigint = (SELECT TOP 1 id FROM game.game_tags WHERE code=N'NEW');
IF @gQc IS NOT NULL AND @tagNew IS NOT NULL AND NOT EXISTS (SELECT 1 FROM game.game_tag_map WHERE game_id=@gQc AND tag_id=@tagNew)
BEGIN
    INSERT INTO game.game_tag_map(game_id, tag_id) VALUES (@gQc, @tagNew);
END

-- Seed RuleSet for QC_01 (optional - engine can run without it)
IF @gQc IS NOT NULL AND NOT EXISTS (SELECT 1 FROM game.game_rule_sets WHERE game_id=@gQc AND version=1)
BEGIN
    INSERT INTO game.game_rule_sets(game_id, version, config_json, is_active)
    VALUES (
        @gQc,
        1,
        N'{
  "engine":"QC_RNG_3600",
  "rows":6,
  "cols":5,
  "colHeights":[6,5,6,5,4],
  "ways":3600,
  "cascade":true,
  "freeSpins":{
    "carryMultiplier":true,
    "scatterAwards":{ "3":10, "4":15, "5":20 },
    "buyFeatureCostX":80
  },
  "multiplier":{ "start":1, "max":1024, "step":"x2_on_each_cascade_win" },
  "limits":{ "maxWinX":5000, "maxCascades":20 },
  "symbols":["A","K","Q","J","HAT","WHISKEY","PISTOL","BANDIT","WILD","SCATTER"],
  "note":"Config for display/admin. Actual math is implemented in server engine."
}',
        1
    );
END

-- Bind active ruleset to game (room_id NULL means default binding)
IF @gQc IS NOT NULL AND NOT EXISTS (SELECT 1 FROM game.game_rule_bindings WHERE game_id=@gQc AND room_id IS NULL)
BEGIN
    DECLARE @rsQc bigint = (SELECT TOP 1 id FROM game.game_rule_sets WHERE game_id=@gQc AND is_active=1 ORDER BY version DESC);
    IF @rsQc IS NOT NULL
    BEGIN
        INSERT INTO game.game_rule_bindings(game_id, room_id, ruleset_id, odds_profile_id)
        VALUES (@gQc, NULL, @rsQc, NULL);
    END
END


IF @gameBac IS NOT NULL AND NOT EXISTS (SELECT 1 FROM game.game_rooms WHERE game_id=@gameBac AND room_code=N'T01')
BEGIN
    INSERT INTO game.game_rooms(game_id, room_code, name, status, mode, min_bet, max_bet, max_players)
    VALUES
    (@gameBac, N'T01', N'Table 01', N'ACTIVE', N'CHIP', 10, 10000, 50),
    (@gameBac, N'T02', N'Table 02', N'ACTIVE', N'CHIP', 100, 50000, 50),
    (@gameBac, N'T03', N'Table 03', N'ACTIVE', N'CHIP', 500, 100000, 50);
END

IF @gSlots IS NOT NULL AND NOT EXISTS (SELECT 1 FROM game.jackpot_pools WHERE game_id=@gSlots)
BEGIN
    INSERT INTO game.jackpot_pools(game_id, pool_balance, contribution_rate)
    VALUES (@gSlots, 0, 0.010000);
END

COMMIT;
GO

/* =========================
   15) QUICK SANITY (optional)
   ========================= */
-- SELECT TOP 5 * FROM game.games ORDER BY id DESC;
-- SELECT TOP 5 * FROM game.game_rooms ORDER BY id DESC;
-- SELECT TOP 5 * FROM wallet.wallets ORDER BY id DESC;
GO
/* =========================
   16) COMPATIBILITY VIEWS (per idea doc naming)
   - The idea doc mentions bet_tickets; the physical tables are game.bets + game.bet_items.
   - These views provide the expected names without duplicating data.
   ========================= */

IF OBJECT_ID('game.bet_tickets','V') IS NULL
    EXEC('CREATE VIEW game.bet_tickets AS
          SELECT
              id                AS bet_ticket_id,
              round_id          AS round_id,
              user_id           AS user_id,
              total_stake       AS total_stake,
              status            AS status,
              placed_at         AS placed_at,
              settled_at        AS settled_at,
              client_request_id AS client_request_id
          FROM game.bets;');
GO

IF OBJECT_ID('game.bet_ticket_items','V') IS NULL
    EXEC('CREATE VIEW game.bet_ticket_items AS
          SELECT
              id             AS bet_ticket_item_id,
              bet_id         AS bet_ticket_id,
              bet_type_code  AS bet_type_code,
              selection_code AS selection_code,
              stake          AS stake,
              odds           AS odds,
              payout         AS payout,
              result_status  AS result_status
          FROM game.bet_items;');
GO
