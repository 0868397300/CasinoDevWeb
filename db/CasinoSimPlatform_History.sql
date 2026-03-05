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
IF DB_ID(N'CasinoSimPlatform_History') IS NULL
BEGIN
    CREATE DATABASE [CasinoSimPlatform_History];
END

GO
USE [CasinoSimPlatform_History];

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
-- FIX: NO ACTION (not SET NULL) to avoid multiple cascade paths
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
      ADD CONSTRAINT CK_game_sessions_mode CHECK (mode IN (N'DEMO', N'CHIP'));

    ALTER TABLE game.game_sessions
      ADD CONSTRAINT CK_game_sessions_status CHECK (status IN (N'STARTED', N'ENDED'));

    CREATE INDEX IX_game_sessions_user ON game.game_sessions(user_id, started_at DESC);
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
-- FIX: NO ACTION to avoid multiple cascade paths
    ALTER TABLE game.room_state_events
      ADD CONSTRAINT FK_room_state_events_round FOREIGN KEY(round_id) REFERENCES game.game_rounds(id) ON DELETE NO ACTION;

    ALTER TABLE game.room_state_events
      ADD CONSTRAINT CK_room_state_events_payload CHECK (payload_json IS NULL OR ISJSON(payload_json)=1);

    CREATE INDEX IX_room_state_events_room_time ON game.room_state_events(room_id, created_at DESC);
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
      ADD CONSTRAINT CK_jackpot_wins_amount CHECK (amount > 0);

    CREATE INDEX IX_jackpot_wins_user_time ON game.jackpot_wins(user_id, created_at DESC);
END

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

