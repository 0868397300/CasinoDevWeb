USE [CasinoSimPlatform_Core];
GO

SELECT id, code, name, icon_url, banner_url, is_active
FROM game.game_categories
ORDER BY display_order, id;
GO

SELECT id, code, name, logo_url, banner_url, is_active
FROM game.game_providers
ORDER BY id;
GO

/*
  Quy ước file trong project:
  - game.game_categories.icon_url   -> uploads/icons/<filename>
  - game.game_categories.banner_url -> uploads/banners/<filename>
  - game.game_providers.logo_url    -> uploads/logos/<filename>
  - game.game_providers.banner_url  -> uploads/banners/<filename>

  DB có thể lưu filename hoặc URL tuyệt đối. Code mới tự chuẩn hóa cả hai kiểu.
*/
