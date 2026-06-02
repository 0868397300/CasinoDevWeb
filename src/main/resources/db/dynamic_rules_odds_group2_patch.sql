USE CasinoSimPlatform_Core;
GO

/* =========================================================
   Dynamic rules/odds seed - Group 1 + Group 2 mini games
   - Chuẩn hóa game.game_rule_sets / game.odds_profiles / game.game_rule_bindings
   - Nhóm 1: Baccarat, Tài Xỉu, Bắn Cá có odds/profile theo từng phòng để dễ test
   - Nhóm 2: Mines, Plinko, Hilo, Jewel có ruleConfig + payout/odds profile động theo game
   ========================================================= */

DECLARE @now datetime2(3) = SYSUTCDATETIME();

/* ---------- Helper pattern: upsert odds profile ---------- */

IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code = N'BACCARAT_T01_CLASSIC')
    UPDATE game.odds_profiles SET name=N'Baccarat T01 Classic odds', params_json=N'{"PLAYER":2.00,"BANKER":1.95,"TIE":9.00,"PLAYER_PAIR":12.00,"BANKER_PAIR":12.00,"BIG":1.54,"SMALL":2.50,"P_DRAGON":31.00,"B_DRAGON":31.00,"odds":{"PLAYER":2.00,"BANKER":1.95,"TIE":9.00,"PLAYER_PAIR":12.00,"BANKER_PAIR":12.00,"BIG":1.54,"SMALL":2.50,"P_DRAGON":31.00,"B_DRAGON":31.00}}', is_active=1 WHERE code=N'BACCARAT_T01_CLASSIC';
ELSE INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at) VALUES(N'BACCARAT_T01_CLASSIC',N'Baccarat T01 Classic odds',N'{"PLAYER":2.00,"BANKER":1.95,"TIE":9.00,"PLAYER_PAIR":12.00,"BANKER_PAIR":12.00,"BIG":1.54,"SMALL":2.50,"P_DRAGON":31.00,"B_DRAGON":31.00,"odds":{"PLAYER":2.00,"BANKER":1.95,"TIE":9.00,"PLAYER_PAIR":12.00,"BANKER_PAIR":12.00,"BIG":1.54,"SMALL":2.50,"P_DRAGON":31.00,"B_DRAGON":31.00}}',1,@now);

IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code = N'BACCARAT_T02_SPEED')
    UPDATE game.odds_profiles SET name=N'Baccarat T02 Speed odds', params_json=N'{"PLAYER":2.00,"BANKER":1.94,"TIE":8.50,"PLAYER_PAIR":11.50,"BANKER_PAIR":11.50,"BIG":1.50,"SMALL":2.45,"P_DRAGON":28.00,"B_DRAGON":28.00,"odds":{"PLAYER":2.00,"BANKER":1.94,"TIE":8.50,"PLAYER_PAIR":11.50,"BANKER_PAIR":11.50,"BIG":1.50,"SMALL":2.45,"P_DRAGON":28.00,"B_DRAGON":28.00}}', is_active=1 WHERE code=N'BACCARAT_T02_SPEED';
ELSE INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at) VALUES(N'BACCARAT_T02_SPEED',N'Baccarat T02 Speed odds',N'{"PLAYER":2.00,"BANKER":1.94,"TIE":8.50,"PLAYER_PAIR":11.50,"BANKER_PAIR":11.50,"BIG":1.50,"SMALL":2.45,"P_DRAGON":28.00,"B_DRAGON":28.00,"odds":{"PLAYER":2.00,"BANKER":1.94,"TIE":8.50,"PLAYER_PAIR":11.50,"BANKER_PAIR":11.50,"BIG":1.50,"SMALL":2.45,"P_DRAGON":28.00,"B_DRAGON":28.00}}',1,@now);

IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code = N'BACCARAT_T03_NO_COMMISSION')
    UPDATE game.odds_profiles SET name=N'Baccarat T03 No Commission odds', params_json=N'{"PLAYER":2.00,"BANKER":2.00,"TIE":8.00,"PLAYER_PAIR":11.00,"BANKER_PAIR":11.00,"BIG":1.50,"SMALL":2.40,"P_DRAGON":25.00,"B_DRAGON":25.00,"BANKER_SIX":1.50,"odds":{"PLAYER":2.00,"BANKER":2.00,"TIE":8.00,"PLAYER_PAIR":11.00,"BANKER_PAIR":11.00,"BIG":1.50,"SMALL":2.40,"P_DRAGON":25.00,"B_DRAGON":25.00,"BANKER_SIX":1.50}}', is_active=1 WHERE code=N'BACCARAT_T03_NO_COMMISSION';
ELSE INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at) VALUES(N'BACCARAT_T03_NO_COMMISSION',N'Baccarat T03 No Commission odds',N'{"PLAYER":2.00,"BANKER":2.00,"TIE":8.00,"PLAYER_PAIR":11.00,"BANKER_PAIR":11.00,"BIG":1.50,"SMALL":2.40,"P_DRAGON":25.00,"B_DRAGON":25.00,"BANKER_SIX":1.50,"odds":{"PLAYER":2.00,"BANKER":2.00,"TIE":8.00,"PLAYER_PAIR":11.00,"BANKER_PAIR":11.00,"BIG":1.50,"SMALL":2.40,"P_DRAGON":25.00,"B_DRAGON":25.00,"BANKER_SIX":1.50}}',1,@now);

IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code = N'BACCARAT_VIP')
    UPDATE game.odds_profiles SET name=N'Baccarat VIP odds', params_json=N'{"PLAYER":2.00,"BANKER":1.96,"TIE":9.20,"PLAYER_PAIR":12.50,"BANKER_PAIR":12.50,"BIG":1.56,"SMALL":2.55,"P_DRAGON":32.00,"B_DRAGON":32.00,"odds":{"PLAYER":2.00,"BANKER":1.96,"TIE":9.20,"PLAYER_PAIR":12.50,"BANKER_PAIR":12.50,"BIG":1.56,"SMALL":2.55,"P_DRAGON":32.00,"B_DRAGON":32.00}}', is_active=1 WHERE code=N'BACCARAT_VIP';
ELSE INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at) VALUES(N'BACCARAT_VIP',N'Baccarat VIP odds',N'{"PLAYER":2.00,"BANKER":1.96,"TIE":9.20,"PLAYER_PAIR":12.50,"BANKER_PAIR":12.50,"BIG":1.56,"SMALL":2.55,"P_DRAGON":32.00,"B_DRAGON":32.00,"odds":{"PLAYER":2.00,"BANKER":1.96,"TIE":9.20,"PLAYER_PAIR":12.50,"BANKER_PAIR":12.50,"BIG":1.56,"SMALL":2.55,"P_DRAGON":32.00,"B_DRAGON":32.00}}',1,@now);
GO

DECLARE @now datetime2(3) = SYSUTCDATETIME();

-- Tài Xỉu odds theo từng phòng để dễ nhìn trên UI
DECLARE @tx TABLE(code nvarchar(50), name nvarchar(100), tai decimal(10,3), xiu decimal(10,3));
INSERT INTO @tx VALUES
(N'TAIXIU_TX01',N'Tài Xỉu TX01 newbie x1.980',1.980,1.980),
(N'TAIXIU_TX02',N'Tài Xỉu TX02 standard x1.985',1.985,1.985),
(N'TAIXIU_TX03',N'Tài Xỉu TX03 high x1.990',1.990,1.990),
(N'TAIXIU_TX04',N'Tài Xỉu TX04 master x1.975',1.975,1.975),
(N'TAIXIU_TX05',N'Tài Xỉu TX05 diamond x1.970',1.970,1.970),
(N'TAIXIU_TX06',N'Tài Xỉu TX06 supreme x1.960',1.960,1.960);

MERGE game.odds_profiles AS t
USING (
    SELECT code, name,
           N'{"TAI":' + CONVERT(nvarchar(20), tai) + N',"XIU":' + CONVERT(nvarchar(20), xiu) + N',"odds":{"TAI":' + CONVERT(nvarchar(20), tai) + N',"XIU":' + CONVERT(nvarchar(20), xiu) + N'}}' AS params_json
    FROM @tx
) AS s
ON t.code = s.code
WHEN MATCHED THEN UPDATE SET t.name=s.name, t.params_json=s.params_json, t.is_active=1
WHEN NOT MATCHED THEN INSERT(code,name,params_json,is_active,created_at) VALUES(s.code,s.name,s.params_json,1,@now);
GO

DECLARE @now datetime2(3) = SYSUTCDATETIME();

-- Bắn Cá metadata/payout profile theo phòng. Service hiện trả ruleConfig cho client; phần bắn cá chuyên sâu có thể dùng multiplier theo loại cá sau.
DECLARE @fish TABLE(code nvarchar(50), name nvarchar(100), bullet decimal(10,2), smallFish decimal(10,2), boss decimal(10,2));
INSERT INTO @fish VALUES
(N'FISH_R01_ODDS',N'Bắn Cá R01 dễ',1.00,1.20,35.00),
(N'FISH_R02_ODDS',N'Bắn Cá R02 thường',1.05,1.30,40.00),
(N'FISH_R03_ODDS',N'Bắn Cá R03 khá',1.10,1.40,45.00),
(N'FISH_R04_ODDS',N'Bắn Cá R04 cao',1.15,1.50,50.00),
(N'FISH_R05_ODDS',N'Bắn Cá R05 VIP',1.20,1.65,60.00),
(N'FISH_R06_ODDS',N'Bắn Cá R06 hoàng gia',1.25,1.80,70.00);
MERGE game.odds_profiles AS t
USING (
    SELECT code, name,
           N'{"bulletCostMultiplier":' + CONVERT(nvarchar(20), bullet) + N',"fishPayout":{"SMALL":' + CONVERT(nvarchar(20), smallFish) + N',"MEDIUM":3.00,"BIG":8.00,"BOSS":' + CONVERT(nvarchar(20), boss) + N'}}' AS params_json
    FROM @fish
) AS s
ON t.code = s.code
WHEN MATCHED THEN UPDATE SET t.name=s.name, t.params_json=s.params_json, t.is_active=1
WHEN NOT MATCHED THEN INSERT(code,name,params_json,is_active,created_at) VALUES(s.code,s.name,s.params_json,1,@now);
GO

DECLARE @now datetime2(3) = SYSUTCDATETIME();

-- Nhóm 2 Mini games odds/payout profile
IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code=N'MINES_DYNAMIC_STD')
    UPDATE game.odds_profiles SET name=N'Mines dynamic payout chuẩn', params_json=N'{"houseFactor":0.970,"multiplierScale":2,"oddsNote":"multiplier = houseFactor * product(gridRemaining/safeRemaining)"}', is_active=1 WHERE code=N'MINES_DYNAMIC_STD';
ELSE INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at) VALUES(N'MINES_DYNAMIC_STD',N'Mines dynamic payout chuẩn',N'{"houseFactor":0.970,"multiplierScale":2,"oddsNote":"multiplier = houseFactor * product(gridRemaining/safeRemaining)"}',1,@now);

IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code=N'PLINKO_DYNAMIC_STD')
    UPDATE game.odds_profiles SET name=N'Plinko dynamic multipliers chuẩn', params_json=N'{"multipliers":{"14":{"LOW":[8,3,1.5,1.2,1.1,1,0.8,0.7,0.8,1,1.1,1.2,1.5,3,8],"MEDIUM":[18,3.2,1.6,1.3,1.2,1.1,1,0.5,1,1.1,1.2,1.3,1.6,3.2,18],"HIGH":[45,9,3.5,1.8,1.3,0.8,0.4,0.2,0.4,0.8,1.3,1.8,3.5,9,45]}},"defaultAnchors":{"LOW":[5.6,3.2,1.6,1.2,1,0.9,0.8],"MEDIUM":[13,5.6,2.4,1.4,1,0.6,0.3],"HIGH":[29,9,4,1.8,0.8,0.4,0.2]}}', is_active=1 WHERE code=N'PLINKO_DYNAMIC_STD';
ELSE INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at) VALUES(N'PLINKO_DYNAMIC_STD',N'Plinko dynamic multipliers chuẩn',N'{"multipliers":{"14":{"LOW":[8,3,1.5,1.2,1.1,1,0.8,0.7,0.8,1,1.1,1.2,1.5,3,8],"MEDIUM":[18,3.2,1.6,1.3,1.2,1.1,1,0.5,1,1.1,1.2,1.3,1.6,3.2,18],"HIGH":[45,9,3.5,1.8,1.3,0.8,0.4,0.2,0.4,0.8,1.3,1.8,3.5,9,45]}},"defaultAnchors":{"LOW":[5.6,3.2,1.6,1.2,1,0.9,0.8],"MEDIUM":[13,5.6,2.4,1.4,1,0.6,0.3],"HIGH":[29,9,4,1.8,0.8,0.4,0.2]}}',1,@now);

IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code=N'HILO_DYNAMIC_STD')
    UPDATE game.odds_profiles SET name=N'HiLo dynamic odds chuẩn', params_json=N'{"houseFactor":0.920,"sameAllowed":true,"oddsNote":"odds = remainingCards / favorableCards * houseFactor"}', is_active=1 WHERE code=N'HILO_DYNAMIC_STD';
ELSE INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at) VALUES(N'HILO_DYNAMIC_STD',N'HiLo dynamic odds chuẩn',N'{"houseFactor":0.920,"sameAllowed":true,"oddsNote":"odds = remainingCards / favorableCards * houseFactor"}',1,@now);

IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code=N'JEWEL_DYNAMIC_STD')
    UPDATE game.odds_profiles SET name=N'Jewel dynamic multiplier/risk chuẩn', params_json=N'{"stage1Step":0.01,"stage2Base":1.10,"stage2Step":0.10,"stage3Base":10.00,"stage3Step":1.00,"stage4Base":100.00,"stage4Step":10.00,"maxMultiplier":1000.00,"riskAt10":0.60,"riskAt100":0.75,"riskAt500":0.90,"riskBaseStage1":0.03,"riskStepStage1":0.005,"riskBaseStage2":0.10,"riskStepStage2":0.006,"riskBaseStage3":0.25,"riskStepStage3":0.0043,"riskBaseStage4":0.42,"riskStepStage4":0.0033,"riskAfter99":0.60}', is_active=1 WHERE code=N'JEWEL_DYNAMIC_STD';
ELSE INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at) VALUES(N'JEWEL_DYNAMIC_STD',N'Jewel dynamic multiplier/risk chuẩn',N'{"stage1Step":0.01,"stage2Base":1.10,"stage2Step":0.10,"stage3Base":10.00,"stage3Step":1.00,"stage4Base":100.00,"stage4Step":10.00,"maxMultiplier":1000.00,"riskAt10":0.60,"riskAt100":0.75,"riskAt500":0.90,"riskBaseStage1":0.03,"riskStepStage1":0.005,"riskBaseStage2":0.10,"riskStepStage2":0.006,"riskBaseStage3":0.25,"riskStepStage3":0.0043,"riskBaseStage4":0.42,"riskStepStage4":0.0033,"riskAfter99":0.60}',1,@now);
GO

/* ---------- Rule sets cho nhóm 2 nếu chưa có ---------- */
DECLARE @now datetime2(3) = SYSUTCDATETIME();
DECLARE @gameId bigint;

SELECT @gameId = id FROM game.games WHERE code=N'MINES_DT_01';
IF @gameId IS NOT NULL AND NOT EXISTS (SELECT 1 FROM game.game_rule_sets WHERE game_id=@gameId AND version=1)
    INSERT INTO game.game_rule_sets(game_id,version,config_json,is_active,created_at)
    VALUES(@gameId,1,N'{"engine":"MINES_DT_V1","gridSize":25,"minMines":1,"maxMines":24,"defaultMines":5,"minBet":10,"cashoutAfterSafeTiles":1,"clientHints":{"title":"Mines dynamic DB","showNextWin":true}}',1,@now);

SELECT @gameId = id FROM game.games WHERE code=N'PLINKO_DT_01';
IF @gameId IS NOT NULL AND NOT EXISTS (SELECT 1 FROM game.game_rule_sets WHERE game_id=@gameId AND version=1)
    INSERT INTO game.game_rule_sets(game_id,version,config_json,is_active,created_at)
    VALUES(@gameId,1,N'{"engine":"PLINKO_DT_V1","minRows":8,"maxRows":16,"defaultRows":14,"defaultRisk":"MEDIUM","riskLevels":["LOW","MEDIUM","HIGH"],"clientHints":{"title":"Plinko dynamic DB","showBucketMultipliers":true}}',1,@now);

SELECT @gameId = id FROM game.games WHERE code=N'HILO_DT_01';
IF @gameId IS NOT NULL AND NOT EXISTS (SELECT 1 FROM game.game_rule_sets WHERE game_id=@gameId AND version=1)
    INSERT INTO game.game_rule_sets(game_id,version,config_json,is_active,created_at)
    VALUES(@gameId,1,N'{"engine":"HILO_DT_V1","deckCount":1,"skipLimit":3,"allowSame":true,"minBet":10,"clientHints":{"title":"HiLo dynamic DB","showOdds":true}}',1,@now);

SELECT @gameId = id FROM game.games WHERE code=N'JEWEL_DT_01';
IF @gameId IS NOT NULL AND NOT EXISTS (SELECT 1 FROM game.game_rule_sets WHERE game_id=@gameId AND version=1)
    INSERT INTO game.game_rule_sets(game_id,version,config_json,is_active,created_at)
    VALUES(@gameId,1,N'{"engine":"JEWEL_DT_V1","minBet":10,"clickStages":[{"from":1,"to":10,"label":"+0.01 mỗi click"},{"from":11,"to":99,"label":"+0.10 mỗi click"},{"from":100,"to":189,"label":"+1.00 mỗi click"},{"from":190,"to":9999,"label":"+10.00 mỗi click"}],"clientHints":{"title":"Jewel dynamic DB","showBreakRisk":true}}',1,@now);
GO

/* ---------- Bind rule/odds vào game hoặc từng phòng ---------- */
DECLARE @now datetime2(3) = SYSUTCDATETIME();
DECLARE @g bigint, @r bigint, @rs bigint, @op bigint;

-- Baccarat: gán từng bàn khác odds để test trực tiếp trên UI
SELECT @g=id FROM game.games WHERE code=N'BACCARAT_01';
IF @g IS NOT NULL
BEGIN
    -- default T01 classic
    SELECT @r = id FROM game.game_rooms WHERE game_id=@g AND room_code=N'T01'; SELECT @rs = id FROM game.game_rule_sets WHERE game_id=@g AND version=1; SELECT @op = id FROM game.odds_profiles WHERE code=N'BACCARAT_T01_CLASSIC';
    IF @r IS NOT NULL AND @rs IS NOT NULL AND @op IS NOT NULL BEGIN IF EXISTS(SELECT 1 FROM game.game_rule_bindings WHERE game_id=@g AND room_id=@r) UPDATE game.game_rule_bindings SET ruleset_id=@rs, odds_profile_id=@op WHERE game_id=@g AND room_id=@r; ELSE INSERT INTO game.game_rule_bindings(game_id,room_id,ruleset_id,odds_profile_id,created_at) VALUES(@g,@r,@rs,@op,@now); END
    SELECT @r = id FROM game.game_rooms WHERE game_id=@g AND room_code=N'T02'; SELECT @rs = id FROM game.game_rule_sets WHERE game_id=@g AND version=2; SELECT @op = id FROM game.odds_profiles WHERE code=N'BACCARAT_T02_SPEED';
    IF @r IS NOT NULL AND @rs IS NOT NULL AND @op IS NOT NULL BEGIN IF EXISTS(SELECT 1 FROM game.game_rule_bindings WHERE game_id=@g AND room_id=@r) UPDATE game.game_rule_bindings SET ruleset_id=@rs, odds_profile_id=@op WHERE game_id=@g AND room_id=@r; ELSE INSERT INTO game.game_rule_bindings(game_id,room_id,ruleset_id,odds_profile_id,created_at) VALUES(@g,@r,@rs,@op,@now); END
    SELECT @r = id FROM game.game_rooms WHERE game_id=@g AND room_code=N'T03'; SELECT @rs = id FROM game.game_rule_sets WHERE game_id=@g AND version=3; SELECT @op = id FROM game.odds_profiles WHERE code=N'BACCARAT_T03_NO_COMMISSION';
    IF @r IS NOT NULL AND @rs IS NOT NULL AND @op IS NOT NULL BEGIN IF EXISTS(SELECT 1 FROM game.game_rule_bindings WHERE game_id=@g AND room_id=@r) UPDATE game.game_rule_bindings SET ruleset_id=@rs, odds_profile_id=@op WHERE game_id=@g AND room_id=@r; ELSE INSERT INTO game.game_rule_bindings(game_id,room_id,ruleset_id,odds_profile_id,created_at) VALUES(@g,@r,@rs,@op,@now); END
    -- Các bàn còn lại dùng VIP odds để nhìn khác T01/T02/T03
    SELECT @rs = id FROM game.game_rule_sets WHERE game_id=@g AND version=1; SELECT @op = id FROM game.odds_profiles WHERE code=N'BACCARAT_VIP';
    DECLARE cur_bac CURSOR LOCAL FAST_FORWARD FOR SELECT id FROM game.game_rooms WHERE game_id=@g AND room_code IN (N'T04',N'T05',N'T06',N'T07',N'T08');
    OPEN cur_bac; FETCH NEXT FROM cur_bac INTO @r;
    WHILE @@FETCH_STATUS = 0 BEGIN IF EXISTS(SELECT 1 FROM game.game_rule_bindings WHERE game_id=@g AND room_id=@r) UPDATE game.game_rule_bindings SET ruleset_id=@rs, odds_profile_id=@op WHERE game_id=@g AND room_id=@r; ELSE INSERT INTO game.game_rule_bindings(game_id,room_id,ruleset_id,odds_profile_id,created_at) VALUES(@g,@r,@rs,@op,@now); FETCH NEXT FROM cur_bac INTO @r; END
    CLOSE cur_bac; DEALLOCATE cur_bac;
END
GO

DECLARE @now datetime2(3) = SYSUTCDATETIME();
DECLARE @g bigint, @r bigint, @rs bigint, @op bigint;

-- Tài Xỉu: TX01-TX06 mỗi phòng khác odds một chút
SELECT @g=id FROM game.games WHERE code=N'TAIXIU_01';
SELECT @rs=id FROM game.game_rule_sets WHERE game_id=@g AND version=1;
IF @g IS NOT NULL AND @rs IS NOT NULL
BEGIN
    DECLARE cur_tx CURSOR LOCAL FAST_FORWARD FOR
        SELECT r.id, p.id
        FROM game.game_rooms r
        JOIN (VALUES
            (N'TX01',N'TAIXIU_TX01'),(N'TX02',N'TAIXIU_TX02'),(N'TX03',N'TAIXIU_TX03'),
            (N'TX04',N'TAIXIU_TX04'),(N'TX05',N'TAIXIU_TX05'),(N'TX06',N'TAIXIU_TX06')
        ) v(room_code, odds_code) ON v.room_code = r.room_code
        JOIN game.odds_profiles p ON p.code = v.odds_code
        WHERE r.game_id=@g;
    OPEN cur_tx; FETCH NEXT FROM cur_tx INTO @r, @op;
    WHILE @@FETCH_STATUS = 0 BEGIN IF EXISTS(SELECT 1 FROM game.game_rule_bindings WHERE game_id=@g AND room_id=@r) UPDATE game.game_rule_bindings SET ruleset_id=@rs, odds_profile_id=@op WHERE game_id=@g AND room_id=@r; ELSE INSERT INTO game.game_rule_bindings(game_id,room_id,ruleset_id,odds_profile_id,created_at) VALUES(@g,@r,@rs,@op,@now); FETCH NEXT FROM cur_tx INTO @r, @op; END
    CLOSE cur_tx; DEALLOCATE cur_tx;
END
GO

DECLARE @now datetime2(3) = SYSUTCDATETIME();
DECLARE @g bigint, @r bigint, @rs bigint, @op bigint;

-- Bắn Cá: từng phòng có profile khác nhau để client/backend đọc ruleConfig khác nhau
SELECT @g=id FROM game.games WHERE code=N'FISH_01';
SELECT TOP 1 @rs=id FROM game.game_rule_sets WHERE game_id=@g AND is_active=1 ORDER BY version DESC, id DESC;
IF @g IS NOT NULL AND @rs IS NOT NULL
BEGIN
    DECLARE cur_fish CURSOR LOCAL FAST_FORWARD FOR
        SELECT r.id, p.id
        FROM game.game_rooms r
        JOIN (VALUES
            (N'FISH_R01',N'FISH_R01_ODDS'),(N'FISH_R02',N'FISH_R02_ODDS'),(N'FISH_R03',N'FISH_R03_ODDS'),
            (N'FISH_R04',N'FISH_R04_ODDS'),(N'FISH_R05',N'FISH_R05_ODDS'),(N'FISH_R06',N'FISH_R06_ODDS')
        ) v(room_code, odds_code) ON v.room_code = r.room_code
        JOIN game.odds_profiles p ON p.code = v.odds_code
        WHERE r.game_id=@g;
    OPEN cur_fish; FETCH NEXT FROM cur_fish INTO @r, @op;
    WHILE @@FETCH_STATUS = 0 BEGIN IF EXISTS(SELECT 1 FROM game.game_rule_bindings WHERE game_id=@g AND room_id=@r) UPDATE game.game_rule_bindings SET ruleset_id=@rs, odds_profile_id=@op WHERE game_id=@g AND room_id=@r; ELSE INSERT INTO game.game_rule_bindings(game_id,room_id,ruleset_id,odds_profile_id,created_at) VALUES(@g,@r,@rs,@op,@now); FETCH NEXT FROM cur_fish INTO @r, @op; END
    CLOSE cur_fish; DEALLOCATE cur_fish;
END
GO

DECLARE @now datetime2(3) = SYSUTCDATETIME();
DECLARE @g bigint, @rs bigint, @op bigint;

-- Nhóm 2 mini game: hiện là game đơn, nên binding theo game room_id=NULL
DECLARE cur_mini CURSOR LOCAL FAST_FORWARD FOR
SELECT g.id, rs.id, op.id
FROM (VALUES
    (N'MINES_DT_01',N'MINES_DYNAMIC_STD'),
    (N'PLINKO_DT_01',N'PLINKO_DYNAMIC_STD'),
    (N'HILO_DT_01',N'HILO_DYNAMIC_STD'),
    (N'JEWEL_DT_01',N'JEWEL_DYNAMIC_STD')
) v(game_code, odds_code)
JOIN game.games g ON g.code = v.game_code
JOIN game.game_rule_sets rs ON rs.game_id = g.id AND rs.version = 1 AND rs.is_active = 1
JOIN game.odds_profiles op ON op.code = v.odds_code AND op.is_active = 1;
OPEN cur_mini; FETCH NEXT FROM cur_mini INTO @g, @rs, @op;
WHILE @@FETCH_STATUS = 0
BEGIN
    IF EXISTS(SELECT 1 FROM game.game_rule_bindings WHERE game_id=@g AND room_id IS NULL)
        UPDATE game.game_rule_bindings SET ruleset_id=@rs, odds_profile_id=@op WHERE game_id=@g AND room_id IS NULL;
    ELSE
        INSERT INTO game.game_rule_bindings(game_id,room_id,ruleset_id,odds_profile_id,created_at) VALUES(@g,NULL,@rs,@op,@now);
    FETCH NEXT FROM cur_mini INTO @g, @rs, @op;
END
CLOSE cur_mini; DEALLOCATE cur_mini;
GO

-- Kiểm tra nhanh sau khi chạy patch
SELECT g.code AS game_code, r.room_code, rs.version AS ruleset_version, op.code AS odds_code, op.name AS odds_name
FROM game.game_rule_bindings b
JOIN game.games g ON g.id = b.game_id
LEFT JOIN game.game_rooms r ON r.id = b.room_id
JOIN game.game_rule_sets rs ON rs.id = b.ruleset_id
LEFT JOIN game.odds_profiles op ON op.id = b.odds_profile_id
WHERE g.code IN (N'BACCARAT_01',N'TAIXIU_01',N'FISH_01',N'MINES_DT_01',N'PLINKO_DT_01',N'HILO_DT_01',N'JEWEL_DT_01')
ORDER BY g.code, r.room_code;
GO
