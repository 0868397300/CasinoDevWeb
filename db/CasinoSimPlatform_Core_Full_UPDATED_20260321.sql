USE [master]
GO
/****** Object:  Database [CasinoSimPlatform_Core]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE DATABASE [CasinoSimPlatform_Core]
 CONTAINMENT = NONE
 ON  PRIMARY 
( NAME = N'CasinoSimPlatform_Core', FILENAME = N'C:\Program Files\Microsoft SQL Server\MSSQL16.MSSQLSERVER\MSSQL\DATA\CasinoSimPlatform_Core.mdf' , SIZE = 73728KB , MAXSIZE = UNLIMITED, FILEGROWTH = 65536KB )
 LOG ON 
( NAME = N'CasinoSimPlatform_Core_log', FILENAME = N'C:\Program Files\Microsoft SQL Server\MSSQL16.MSSQLSERVER\MSSQL\DATA\CasinoSimPlatform_Core_log.ldf' , SIZE = 8192KB , MAXSIZE = 2048GB , FILEGROWTH = 65536KB )
 WITH CATALOG_COLLATION = DATABASE_DEFAULT, LEDGER = OFF
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET COMPATIBILITY_LEVEL = 160
GO
IF (1 = FULLTEXTSERVICEPROPERTY('IsFullTextInstalled'))
begin
EXEC [CasinoSimPlatform_Core].[dbo].[sp_fulltext_database] @action = 'enable'
end
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET ANSI_NULL_DEFAULT OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET ANSI_NULLS OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET ANSI_PADDING OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET ANSI_WARNINGS OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET ARITHABORT OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET AUTO_CLOSE OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET AUTO_SHRINK OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET AUTO_UPDATE_STATISTICS ON 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET CURSOR_CLOSE_ON_COMMIT OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET CURSOR_DEFAULT  GLOBAL 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET CONCAT_NULL_YIELDS_NULL OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET NUMERIC_ROUNDABORT OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET QUOTED_IDENTIFIER OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET RECURSIVE_TRIGGERS OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET  ENABLE_BROKER 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET AUTO_UPDATE_STATISTICS_ASYNC OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET DATE_CORRELATION_OPTIMIZATION OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET TRUSTWORTHY OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET ALLOW_SNAPSHOT_ISOLATION OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET PARAMETERIZATION SIMPLE 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET READ_COMMITTED_SNAPSHOT OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET HONOR_BROKER_PRIORITY OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET RECOVERY FULL 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET  MULTI_USER 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET PAGE_VERIFY CHECKSUM  
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET DB_CHAINING OFF 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET FILESTREAM( NON_TRANSACTED_ACCESS = OFF ) 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET TARGET_RECOVERY_TIME = 60 SECONDS 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET DELAYED_DURABILITY = DISABLED 
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET ACCELERATED_DATABASE_RECOVERY = OFF  
GO
EXEC sys.sp_db_vardecimal_storage_format N'CasinoSimPlatform_Core', N'ON'
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET QUERY_STORE = ON
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET QUERY_STORE (OPERATION_MODE = READ_WRITE, CLEANUP_POLICY = (STALE_QUERY_THRESHOLD_DAYS = 30), DATA_FLUSH_INTERVAL_SECONDS = 900, INTERVAL_LENGTH_MINUTES = 60, MAX_STORAGE_SIZE_MB = 1000, QUERY_CAPTURE_MODE = AUTO, SIZE_BASED_CLEANUP_MODE = AUTO, MAX_PLANS_PER_QUERY = 200, WAIT_STATS_CAPTURE_MODE = ON)
GO
USE [CasinoSimPlatform_Core]
GO
/****** Object:  Schema [admin]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE SCHEMA [admin]
GO
/****** Object:  Schema [core]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE SCHEMA [core]
GO
/****** Object:  Schema [game]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE SCHEMA [game]
GO
/****** Object:  Schema [payment]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE SCHEMA [payment]
GO
/****** Object:  Schema [promo]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE SCHEMA [promo]
GO
/****** Object:  Schema [risk]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE SCHEMA [risk]
GO
/****** Object:  Schema [support]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE SCHEMA [support]
GO
/****** Object:  Schema [wallet]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE SCHEMA [wallet]
GO
/****** Object:  Table [admin].[admin_actions]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [admin].[admin_actions](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[admin_user_id] [bigint] NOT NULL,
	[action_type] [nvarchar](80) NOT NULL,
	[target_type] [nvarchar](50) NOT NULL,
	[target_id] [bigint] NOT NULL,
	[reason] [nvarchar](400) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_admin_actions] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [admin].[audit_logs]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [admin].[audit_logs](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[actor_user_id] [bigint] NOT NULL,
	[actor_role] [nvarchar](50) NOT NULL,
	[action] [nvarchar](80) NOT NULL,
	[target_type] [nvarchar](50) NOT NULL,
	[target_id] [bigint] NOT NULL,
	[meta_json] [nvarchar](max) NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_audit_logs] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [core].[otp_requests]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [core].[otp_requests](
	[id] [uniqueidentifier] NOT NULL,
	[user_id] [bigint] NULL,
	[channel] [nvarchar](10) NOT NULL,
	[otp_hash] [nvarchar](200) NOT NULL,
	[expires_at] [datetime2](3) NOT NULL,
	[consumed_at] [datetime2](3) NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_otp_requests] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [core].[refresh_tokens]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [core].[refresh_tokens](
	[id] [uniqueidentifier] NOT NULL,
	[user_id] [bigint] NOT NULL,
	[token_hash] [nvarchar](200) NOT NULL,
	[expires_at] [datetime2](3) NOT NULL,
	[revoked_at] [datetime2](3) NULL,
	[device_id] [uniqueidentifier] NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_refresh_tokens] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [core].[roles]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [core].[roles](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
 CONSTRAINT [PK_roles] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [core].[security_events]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [core].[security_events](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[user_id] [bigint] NULL,
	[type] [nvarchar](50) NOT NULL,
	[ip] [nvarchar](64) NULL,
	[user_agent] [nvarchar](400) NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_security_events] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [core].[user_credentials]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [core].[user_credentials](
	[user_id] [bigint] NOT NULL,
	[password_hash] [nvarchar](255) NOT NULL,
	[password_changed_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_user_credentials] PRIMARY KEY CLUSTERED 
(
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [core].[user_devices]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [core].[user_devices](
	[id] [uniqueidentifier] NOT NULL,
	[user_id] [bigint] NOT NULL,
	[device_fingerprint] [nvarchar](128) NOT NULL,
	[platform] [nvarchar](20) NOT NULL,
	[last_seen_at] [datetime2](3) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_user_devices] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [core].[user_roles]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [core].[user_roles](
	[user_id] [bigint] NOT NULL,
	[role_id] [bigint] NOT NULL,
 CONSTRAINT [PK_user_roles] PRIMARY KEY CLUSTERED 
(
	[user_id] ASC,
	[role_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [core].[users]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [core].[users](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[public_id] [uniqueidentifier] NOT NULL,
	[username] [nvarchar](50) NOT NULL,
	[email] [nvarchar](254) NULL,
	[phone] [nvarchar](20) NULL,
	[status] [nvarchar](20) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
	[updated_at] [datetime2](3) NULL,
	[last_login_at] [datetime2](3) NULL,
 CONSTRAINT [PK_users] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[game_assets]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[game_assets](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[game_id] [bigint] NOT NULL,
	[type] [nvarchar](20) NOT NULL,
	[url] [nvarchar](500) NOT NULL,
	[sort_order] [int] NOT NULL,
 CONSTRAINT [PK_game_assets] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[game_categories]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[game_categories](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[icon_url] [nvarchar](500) NULL,
	[banner_url] [nvarchar](500) NULL,
	[display_order] [int] NOT NULL,
	[is_active] [bit] NOT NULL,
 CONSTRAINT [PK_game_categories] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[game_providers]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[game_providers](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[website] [nvarchar](255) NULL,
	[logo_url] [nvarchar](500) NULL,
	[banner_url] [nvarchar](500) NULL,
	[is_active] [bit] NOT NULL,
 CONSTRAINT [PK_game_providers] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[game_rooms]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[game_rooms](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[game_id] [bigint] NOT NULL,
	[room_code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](120) NOT NULL,
	[status] [nvarchar](20) NOT NULL,
	[mode] [nvarchar](10) NOT NULL,
	[min_bet] [bigint] NOT NULL,
	[max_bet] [bigint] NOT NULL,
	[max_players] [int] NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_game_rooms] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[game_rule_bindings]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[game_rule_bindings](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[game_id] [bigint] NOT NULL,
	[room_id] [bigint] NULL,
	[ruleset_id] [bigint] NOT NULL,
	[odds_profile_id] [bigint] NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_game_rule_bindings] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[game_rule_sets]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[game_rule_sets](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[game_id] [bigint] NOT NULL,
	[version] [int] NOT NULL,
	[config_json] [nvarchar](max) NOT NULL,
	[is_active] [bit] NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_game_rule_sets] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [game].[game_tag_map]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[game_tag_map](
	[game_id] [bigint] NOT NULL,
	[tag_id] [bigint] NOT NULL,
 CONSTRAINT [PK_game_tag_map] PRIMARY KEY CLUSTERED 
(
	[game_id] ASC,
	[tag_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[game_tags]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[game_tags](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[active] [int] NOT NULL,
 CONSTRAINT [PK_game_tags] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[game_types]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[game_types](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[description] [nvarchar](500) NULL,
	[is_active] [bit] NOT NULL,
 CONSTRAINT [PK_game_types] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[games]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[games](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](80) NOT NULL,
	[name] [nvarchar](150) NOT NULL,
	[thumbnail_url] [nvarchar](500) NULL,
	[banner_url] [nvarchar](500) NULL,
	[category_id] [bigint] NOT NULL,
	[provider_id] [bigint] NOT NULL,
	[game_type_id] [bigint] NOT NULL,
	[status] [nvarchar](20) NOT NULL,
	[min_bet] [bigint] NOT NULL,
	[max_bet] [bigint] NOT NULL,
	[has_demo] [bit] NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
	[updated_at] [datetime2](3) NULL,
 CONSTRAINT [PK_games] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[jackpot_pools]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[jackpot_pools](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[game_id] [bigint] NOT NULL,
	[pool_balance] [bigint] NOT NULL,
	[contribution_rate] [decimal](18, 6) NOT NULL,
	[last_won_at] [datetime2](3) NULL,
	[updated_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_jackpot_pools] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[leaderboard_entries]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[leaderboard_entries](
	[leaderboard_id] [bigint] NOT NULL,
	[user_id] [bigint] NOT NULL,
	[score] [bigint] NOT NULL,
	[rank] [int] NOT NULL,
 CONSTRAINT [PK_leaderboard_entries] PRIMARY KEY CLUSTERED 
(
	[leaderboard_id] ASC,
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[leaderboards]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[leaderboards](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[scope] [nvarchar](20) NOT NULL,
	[game_id] [bigint] NULL,
	[period_start] [date] NOT NULL,
	[period_end] [date] NOT NULL,
 CONSTRAINT [PK_leaderboards] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[odds_profiles]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[odds_profiles](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[params_json] [nvarchar](max) NOT NULL,
	[is_active] [bit] NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_odds_profiles] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [game].[room_members]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[room_members](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[room_id] [bigint] NOT NULL,
	[user_id] [bigint] NOT NULL,
	[seat_no] [int] NULL,
	[joined_at] [datetime2](3) NOT NULL,
	[left_at] [datetime2](3) NULL,
	[last_seen_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_room_members] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[user_favorites]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[user_favorites](
	[user_id] [bigint] NOT NULL,
	[game_id] [bigint] NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_user_favorites] PRIMARY KEY CLUSTERED 
(
	[user_id] ASC,
	[game_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [game].[user_recent_games]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [game].[user_recent_games](
	[user_id] [bigint] NOT NULL,
	[game_id] [bigint] NOT NULL,
	[last_played_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_user_recent_games] PRIMARY KEY CLUSTERED 
(
	[user_id] ASC,
	[game_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [payment].[deposit_events]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [payment].[deposit_events](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[deposit_order_id] [bigint] NOT NULL,
	[event_type] [nvarchar](30) NOT NULL,
	[raw_payload] [nvarchar](max) NOT NULL,
	[signature_ok] [bit] NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_deposit_events] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [payment].[deposit_orders]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [payment].[deposit_orders](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[user_id] [bigint] NOT NULL,
	[package_id] [bigint] NULL,
	[order_code] [nvarchar](60) NOT NULL,
	[amount] [decimal](18, 2) NOT NULL,
	[status] [nvarchar](20) NOT NULL,
	[gateway] [nvarchar](30) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
	[completed_at] [datetime2](3) NULL,
	[selected_promotion_id] [bigint] NULL,
	[vnp_transaction_no] [nvarchar](100) NULL,
	[bank_code] [nvarchar](50) NULL,
	[pay_date] [datetime2](3) NULL,
 CONSTRAINT [PK_deposit_orders] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [payment].[deposit_packages]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [payment].[deposit_packages](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[price_amount] [decimal](18, 2) NOT NULL,
	[chip_amount] [bigint] NOT NULL,
	[bonus_chip] [bigint] NOT NULL,
	[is_active] [bit] NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_deposit_packages] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [payment].[payment_gateway_configs]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [payment].[payment_gateway_configs](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[gateway] [nvarchar](30) NOT NULL,
	[mode] [nvarchar](10) NOT NULL,
	[merchant_code] [nvarchar](50) NOT NULL,
	[secret] [nvarchar](200) NOT NULL,
	[return_url] [nvarchar](500) NOT NULL,
	[ipn_url] [nvarchar](500) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_payment_gateway_configs] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [payment].[payout_events]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [payment].[payout_events](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[payout_job_id] [bigint] NOT NULL,
	[event_type] [nvarchar](30) NOT NULL,
	[raw_payload] [nvarchar](max) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_payout_events] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [payment].[payout_jobs]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [payment].[payout_jobs](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[withdraw_request_id] [bigint] NOT NULL,
	[provider] [nvarchar](20) NOT NULL,
	[status] [nvarchar](20) NOT NULL,
	[requested_at] [datetime2](3) NULL,
	[completed_at] [datetime2](3) NULL,
 CONSTRAINT [PK_payout_jobs] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [payment].[withdraw_channels]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [payment].[withdraw_channels](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](30) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[is_active] [bit] NOT NULL,
 CONSTRAINT [PK_withdraw_channels] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [payment].[withdraw_requests]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [payment].[withdraw_requests](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[user_id] [bigint] NOT NULL,
	[channel_id] [bigint] NOT NULL,
	[amount_chip] [bigint] NOT NULL,
	[status] [nvarchar](30) NOT NULL,
	[note] [nvarchar](400) NULL,
	[created_at] [datetime2](3) NOT NULL,
	[decided_at] [datetime2](3) NULL,
 CONSTRAINT [PK_withdraw_requests] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [promo].[mission_progress]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [promo].[mission_progress](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[mission_id] [bigint] NOT NULL,
	[user_id] [bigint] NOT NULL,
	[progress_json] [nvarchar](max) NOT NULL,
	[status] [nvarchar](15) NOT NULL,
	[updated_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_mission_progress] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [promo].[missions]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [promo].[missions](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](150) NOT NULL,
	[thumbnail_url] [nvarchar](500) NULL,
	[banner_url] [nvarchar](500) NULL,
	[period] [nvarchar](10) NOT NULL,
	[target_json] [nvarchar](max) NOT NULL,
	[reward_chip] [bigint] NOT NULL,
	[is_active] [bit] NOT NULL,
 CONSTRAINT [PK_missions] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [promo].[promotion_claims]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [promo].[promotion_claims](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[promotion_id] [bigint] NOT NULL,
	[user_id] [bigint] NOT NULL,
	[claim_at] [datetime2](3) NOT NULL,
	[granted_chip] [bigint] NOT NULL,
	[ref_type] [nvarchar](30) NULL,
	[ref_id] [bigint] NULL,
	[required_wager] [bigint] NOT NULL,
	[current_wager] [bigint] NOT NULL,
	[wagering_status] [nvarchar](20) NOT NULL,
	[expires_at] [datetime2](3) NULL,
 CONSTRAINT [PK_promotion_claims] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [promo].[promotion_rules]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [promo].[promotion_rules](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[promotion_id] [bigint] NOT NULL,
	[rule_type] [nvarchar](30) NOT NULL,
	[params_json] [nvarchar](max) NOT NULL,
	[max_claims_per_user] [int] NOT NULL,
 CONSTRAINT [PK_promotion_rules] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [promo].[promotions]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [promo].[promotions](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](150) NOT NULL,
	[thumbnail_url] [nvarchar](500) NULL,
	[banner_url] [nvarchar](500) NULL,
	[start_at] [datetime2](3) NOT NULL,
	[end_at] [datetime2](3) NOT NULL,
	[is_active] [bit] NOT NULL,
	[description] [nvarchar](max) NULL,
 CONSTRAINT [PK_promotions] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [promo].[user_vip]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [promo].[user_vip](
	[user_id] [bigint] NOT NULL,
	[vip_tier_id] [bigint] NOT NULL,
	[vip_points] [bigint] NOT NULL,
	[updated_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_user_vip] PRIMARY KEY CLUSTERED 
(
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [promo].[vip_tiers]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [promo].[vip_tiers](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](30) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[min_points] [bigint] NOT NULL,
	[benefits_json] [nvarchar](max) NOT NULL,
 CONSTRAINT [PK_vip_tiers] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [risk].[risk_cases]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [risk].[risk_cases](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[risk_event_id] [bigint] NOT NULL,
	[assigned_admin_id] [bigint] NULL,
	[status] [nvarchar](15) NOT NULL,
	[resolution] [nvarchar](500) NULL,
	[closed_at] [datetime2](3) NULL,
 CONSTRAINT [PK_risk_cases] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [risk].[risk_events]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [risk].[risk_events](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[user_id] [bigint] NOT NULL,
	[rule_id] [bigint] NOT NULL,
	[severity] [nvarchar](10) NOT NULL,
	[status] [nvarchar](10) NOT NULL,
	[meta_json] [nvarchar](max) NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_risk_events] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [risk].[risk_rules]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [risk].[risk_rules](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[code] [nvarchar](50) NOT NULL,
	[name] [nvarchar](150) NOT NULL,
	[thumbnail_url] [nvarchar](500) NULL,
	[banner_url] [nvarchar](500) NULL,
	[params_json] [nvarchar](max) NOT NULL,
	[is_active] [bit] NOT NULL,
 CONSTRAINT [PK_risk_rules] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [support].[device_tokens]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [support].[device_tokens](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[user_id] [bigint] NOT NULL,
	[platform] [nvarchar](10) NOT NULL,
	[token] [nvarchar](300) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
	[revoked_at] [datetime2](3) NULL,
 CONSTRAINT [PK_device_tokens] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [support].[faqs]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [support].[faqs](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[category] [nvarchar](50) NOT NULL,
	[question] [nvarchar](400) NOT NULL,
	[answer] [nvarchar](max) NOT NULL,
	[is_active] [bit] NOT NULL,
	[display_order] [int] NOT NULL,
 CONSTRAINT [PK_faqs] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [support].[notification_receipts]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [support].[notification_receipts](
	[notification_id] [bigint] NOT NULL,
	[user_id] [bigint] NOT NULL,
	[is_read] [bit] NOT NULL,
	[read_at] [datetime2](3) NULL,
 CONSTRAINT [PK_notification_receipts] PRIMARY KEY CLUSTERED 
(
	[notification_id] ASC,
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [support].[notifications]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [support].[notifications](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[type] [nvarchar](50) NOT NULL,
	[title] [nvarchar](200) NOT NULL,
	[body] [nvarchar](max) NOT NULL,
	[payload_json] [nvarchar](max) NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_notifications] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [support].[support_tickets]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [support].[support_tickets](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[user_id] [bigint] NOT NULL,
	[category] [nvarchar](50) NOT NULL,
	[subject] [nvarchar](200) NOT NULL,
	[status] [nvarchar](20) NOT NULL,
	[priority] [nvarchar](10) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
	[closed_at] [datetime2](3) NULL,
 CONSTRAINT [PK_support_tickets] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [support].[ticket_attachments]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [support].[ticket_attachments](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[ticket_id] [bigint] NOT NULL,
	[file_url] [nvarchar](500) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_ticket_attachments] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [support].[ticket_messages]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [support].[ticket_messages](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[ticket_id] [bigint] NOT NULL,
	[sender_type] [nvarchar](10) NOT NULL,
	[message] [nvarchar](max) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_ticket_messages] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [wallet].[balance_snapshots]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [wallet].[balance_snapshots](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[wallet_id] [bigint] NOT NULL,
	[as_of_date] [date] NOT NULL,
	[available_balance] [bigint] NOT NULL,
	[held_balance] [bigint] NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_balance_snapshots] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [wallet].[wallet_holds]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [wallet].[wallet_holds](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[wallet_id] [bigint] NOT NULL,
	[hold_type] [nvarchar](20) NOT NULL,
	[amount] [bigint] NOT NULL,
	[status] [nvarchar](20) NOT NULL,
	[ref_type] [nvarchar](30) NOT NULL,
	[ref_id] [bigint] NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
	[released_at] [datetime2](3) NULL,
 CONSTRAINT [PK_wallet_holds] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [wallet].[wallet_ledger_entries]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [wallet].[wallet_ledger_entries](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[wallet_id] [bigint] NOT NULL,
	[type] [nvarchar](30) NOT NULL,
	[direction] [nvarchar](10) NOT NULL,
	[amount] [bigint] NOT NULL,
	[ref_type] [nvarchar](30) NOT NULL,
	[ref_id] [bigint] NOT NULL,
	[idempotency_key] [nvarchar](120) NOT NULL,
	[created_at] [datetime2](3) NOT NULL,
 CONSTRAINT [PK_wallet_ledger_entries] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [wallet].[wallets]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [wallet].[wallets](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[user_id] [bigint] NOT NULL,
	[currency_code] [nvarchar](10) NOT NULL,
	[available_balance] [bigint] NOT NULL,
	[held_balance] [bigint] NOT NULL,
	[lifetime_earned] [bigint] NOT NULL,
	[updated_at] [datetime2](3) NOT NULL,
	[rv] [timestamp] NOT NULL,
 CONSTRAINT [PK_wallets] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
SET IDENTITY_INSERT [core].[roles] ON 

INSERT [core].[roles] ([id], [code], [name]) VALUES (1, N'PLAYER', N'Player')
INSERT [core].[roles] ([id], [code], [name]) VALUES (2, N'SYS_ADMIN', N'System Admin')
INSERT [core].[roles] ([id], [code], [name]) VALUES (3, N'CORE_ADMIN', N'Core Admin')
INSERT [core].[roles] ([id], [code], [name]) VALUES (4, N'CMS_ADMIN', N'CMS Admin')
INSERT [core].[roles] ([id], [code], [name]) VALUES (5, N'ADMIN_AUDITOR', N'Admin Auditor')
INSERT [core].[roles] ([id], [code], [name]) VALUES (6, N'GAME_MANAGER', N'Game Manager')
INSERT [core].[roles] ([id], [code], [name]) VALUES (7, N'PAYMENT_ADMIN', N'Payment Admin')
INSERT [core].[roles] ([id], [code], [name]) VALUES (8, N'PROMO_MANAGER', N'Promo Manager')
INSERT [core].[roles] ([id], [code], [name]) VALUES (9, N'RISK_ANALYST', N'Risk Analyst')
INSERT [core].[roles] ([id], [code], [name]) VALUES (10, N'SUPPORT_AGENT', N'Support Agent')
INSERT [core].[roles] ([id], [code], [name]) VALUES (11, N'WALLET_ADMIN', N'Wallet Admin')
SET IDENTITY_INSERT [core].[roles] OFF
GO
SET IDENTITY_INSERT [core].[security_events] ON 

INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (1, 1, N'REGISTER', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-05T15:57:18.4620000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (2, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-05T15:57:23.4610000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (3, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-09T03:09:16.2940000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (4, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-09T03:36:48.6520000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (5, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-09T04:05:40.6700000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (6, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-09T04:23:00.9440000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (7, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-09T04:25:47.0550000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (8, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-09T04:26:57.0570000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (9, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-09T04:49:04.6490000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (10, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-11T02:55:09.1500000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (11, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-11T13:07:58.8590000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (12, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-11T13:33:10.9150000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (13, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-11T16:04:14.3470000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (14, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T03:45:17.8890000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (15, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T03:49:19.7990000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (16, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T04:06:26.6970000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (17, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T04:08:28.2150000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (18, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T04:12:55.0930000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (19, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T04:22:51.4210000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (20, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T04:26:23.0720000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (21, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T04:27:56.0040000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (22, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T04:44:24.4410000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (23, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T04:47:22.4900000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (24, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-13T04:53:34.3860000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (25, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-14T11:40:38.7640000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (26, 2, N'REGISTER', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-14T12:13:08.7990000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (27, 3, N'REGISTER', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-14T12:13:27.0080000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (28, 3, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-14T12:14:22.8820000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (29, 2, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-14T12:14:41.0790000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (30, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-14T12:15:23.1280000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (31, 4, N'REGISTER', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-14T12:15:51.8780000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (32, 4, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-14T12:15:56.8490000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (33, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-17T16:35:44.3130000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (34, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-17T16:40:15.2640000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (35, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-17T17:15:31.7000000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (36, 4, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-17T17:31:23.2140000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (37, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-17T17:38:01.5740000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (38, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-17T17:39:15.6780000' AS DateTime2))
INSERT [core].[security_events] ([id], [user_id], [type], [ip], [user_agent], [created_at]) VALUES (39, 1, N'LOGIN', N'0:0:0:0:0:0:0:1', N'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36', CAST(N'2026-03-17T17:49:28.9030000' AS DateTime2))
SET IDENTITY_INSERT [core].[security_events] OFF
GO
INSERT [core].[user_credentials] ([user_id], [password_hash], [password_changed_at]) VALUES (1, N'$2a$10$o66Df5zSJmA.wE87QsTXuOLz8hhQAUymGxYNF9D/W3hGeIOPdRFIO', CAST(N'2026-03-05T15:57:18.3880000' AS DateTime2))
INSERT [core].[user_credentials] ([user_id], [password_hash], [password_changed_at]) VALUES (2, N'$2a$10$JL.5mncUr3hK1ZnQL./dH.OO9MVClPkSsVuSVOqSOVH5QWOcCIzRW', CAST(N'2026-03-14T12:13:08.7240000' AS DateTime2))
INSERT [core].[user_credentials] ([user_id], [password_hash], [password_changed_at]) VALUES (3, N'$2a$10$.vyK6ulHxL5r71/V4I.qDeilO99RDx7JJIIjc/KdeRaMGrVRgxUUm', CAST(N'2026-03-14T12:13:26.9860000' AS DateTime2))
INSERT [core].[user_credentials] ([user_id], [password_hash], [password_changed_at]) VALUES (4, N'$2a$10$Fauldc2BVj1JEqyDLYiFieFxKHpCny0pjCXEUW3yl5j4M8jiLbrh2', CAST(N'2026-03-14T12:15:51.8590000' AS DateTime2))
GO
INSERT [core].[user_roles] ([user_id], [role_id]) VALUES (1, 1)
INSERT [core].[user_roles] ([user_id], [role_id]) VALUES (2, 4)
INSERT [core].[user_roles] ([user_id], [role_id]) VALUES (3, 2)
INSERT [core].[user_roles] ([user_id], [role_id]) VALUES (4, 1)
GO
SET IDENTITY_INSERT [core].[users] ON 

INSERT [core].[users] ([id], [public_id], [username], [email], [phone], [status], [created_at], [updated_at], [last_login_at]) VALUES (1, N'7b5317fc-ab18-f111-aa67-de2d5ff49390', N'okzal2509', N'trongnguyenphu2509@gmail.com', NULL, N'ACTIVE', CAST(N'2026-03-05T15:57:18.3060000' AS DateTime2), NULL, CAST(N'2026-03-17T17:49:28.8990000' AS DateTime2))
INSERT [core].[users] ([id], [public_id], [username], [email], [phone], [status], [created_at], [updated_at], [last_login_at]) VALUES (2, N'4da92e29-9f1f-f111-aa6a-f92bbc9e232c', N'okzal1', N'leducbao21@gmail.com', NULL, N'ACTIVE', CAST(N'2026-03-14T12:13:08.6370000' AS DateTime2), NULL, CAST(N'2026-03-14T12:14:41.0760000' AS DateTime2))
INSERT [core].[users] ([id], [public_id], [username], [email], [phone], [status], [created_at], [updated_at], [last_login_at]) VALUES (3, N'bdf71234-9f1f-f111-aa6a-f92bbc9e232c', N'okzal2', N'ngodanghoang47@gmail.com', NULL, N'ACTIVE', CAST(N'2026-03-14T12:13:26.9120000' AS DateTime2), NULL, CAST(N'2026-03-14T12:14:22.8760000' AS DateTime2))
INSERT [core].[users] ([id], [public_id], [username], [email], [phone], [status], [created_at], [updated_at], [last_login_at]) VALUES (4, N'26246d8a-9f1f-f111-aa6a-f92bbc9e232c', N'okzal3', N'trongnguyenphu@gmail.com', NULL, N'ACTIVE', CAST(N'2026-03-14T12:15:51.7870000' AS DateTime2), NULL, CAST(N'2026-03-17T17:31:23.2100000' AS DateTime2))
SET IDENTITY_INSERT [core].[users] OFF
GO
SET IDENTITY_INSERT [game].[game_assets] ON 

INSERT [game].[game_assets] ([id], [game_id], [type], [url], [sort_order]) VALUES (1, 1, N'THUMBNAIL', N'/client/img/games/baccarat.jpg', 0)
INSERT [game].[game_assets] ([id], [game_id], [type], [url], [sort_order]) VALUES (2, 2, N'THUMBNAIL', N'/client/img/games/taixiu.jpg', 0)
INSERT [game].[game_assets] ([id], [game_id], [type], [url], [sort_order]) VALUES (3, 3, N'THUMBNAIL', N'/client/img/games/slots-mj.jpg', 0)
INSERT [game].[game_assets] ([id], [game_id], [type], [url], [sort_order]) VALUES (4, 4, N'THUMBNAIL', N'/client/img/games/quyet-chien.jpg', 0)
INSERT [game].[game_assets] ([id], [game_id], [type], [url], [sort_order]) VALUES (5, 1, N'BANNER', N'/client/img/banner/baccarat.jpg', 0)
INSERT [game].[game_assets] ([id], [game_id], [type], [url], [sort_order]) VALUES (6, 2, N'BANNER', N'/client/img/banner/taixiu.jpg', 0)
INSERT [game].[game_assets] ([id], [game_id], [type], [url], [sort_order]) VALUES (7, 3, N'BANNER', N'/client/img/banner/slots.jpg', 0)
SET IDENTITY_INSERT [game].[game_assets] OFF
GO
SET IDENTITY_INSERT [game].[game_categories] ON 

INSERT [game].[game_categories] ([id], [code], [name], [icon_url], [banner_url], [display_order], [is_active]) VALUES (1, N'CASINO', N'Casino', N'/client/img/cat/casino.png', N'/client/img/banner/casino.jpg', 1, 1)
INSERT [game].[game_categories] ([id], [code], [name], [icon_url], [banner_url], [display_order], [is_active]) VALUES (2, N'SLOTS', N'Slots', N'/client/img/cat/slots.png', N'/client/img/banner/slots.jpg', 2, 1)
INSERT [game].[game_categories] ([id], [code], [name], [icon_url], [banner_url], [display_order], [is_active]) VALUES (3, N'CARD', N'Game bài', N'/client/img/cat/card.png', N'/client/img/banner/card.jpg', 3, 1)
INSERT [game].[game_categories] ([id], [code], [name], [icon_url], [banner_url], [display_order], [is_active]) VALUES (4, N'ELECTRONIC', N'Điện tử', N'/client/img/cat/card.png', N'/client/img/cat/card.png', 4, 1)
SET IDENTITY_INSERT [game].[game_categories] OFF
GO
SET IDENTITY_INSERT [game].[game_providers] ON 

INSERT [game].[game_providers] ([id], [code], [name], [website], [logo_url], [banner_url], [is_active]) VALUES (1, N'INTERNAL', N'Internal Lobby', NULL, N'/client/img/providers/internal.png', N'/client/img/providers/internal-banner.jpg', 1)
SET IDENTITY_INSERT [game].[game_providers] OFF
GO
SET IDENTITY_INSERT [game].[game_rooms] ON 

INSERT [game].[game_rooms] ([id], [game_id], [room_code], [name], [status], [mode], [min_bet], [max_bet], [max_players], [created_at]) VALUES (1, 1, N'T01', N'Classic A', N'ACTIVE', N'CHIP', 10, 5000, 200, CAST(N'2026-03-02T04:26:51.8970000' AS DateTime2))
INSERT [game].[game_rooms] ([id], [game_id], [room_code], [name], [status], [mode], [min_bet], [max_bet], [max_players], [created_at]) VALUES (2, 1, N'T02', N'Speed Baccarat', N'ACTIVE', N'CHIP', 20, 10000, 200, CAST(N'2026-03-02T04:26:51.8970000' AS DateTime2))
INSERT [game].[game_rooms] ([id], [game_id], [room_code], [name], [status], [mode], [min_bet], [max_bet], [max_players], [created_at]) VALUES (3, 1, N'T03', N'No Commission', N'ACTIVE', N'CHIP', 20, 10000, 200, CAST(N'2026-03-02T04:26:51.8970000' AS DateTime2))
INSERT [game].[game_rooms] ([id], [game_id], [room_code], [name], [status], [mode], [min_bet], [max_bet], [max_players], [created_at]) VALUES (4, 1, N'T04', N'Classic B', N'ACTIVE', N'CHIP', 50, 20000, 200, CAST(N'2026-03-17T14:20:07.6000000' AS DateTime2))
INSERT [game].[game_rooms] ([id], [game_id], [room_code], [name], [status], [mode], [min_bet], [max_bet], [max_players], [created_at]) VALUES (5, 1, N'T05', N'Squeeze Table', N'ACTIVE', N'CHIP', 100, 50000, 150, CAST(N'2026-03-17T14:20:07.6020000' AS DateTime2))
INSERT [game].[game_rooms] ([id], [game_id], [room_code], [name], [status], [mode], [min_bet], [max_bet], [max_players], [created_at]) VALUES (6, 1, N'T06', N'Ruby VIP', N'ACTIVE', N'CHIP', 500, 100000, 120, CAST(N'2026-03-17T14:20:07.6020000' AS DateTime2))
INSERT [game].[game_rooms] ([id], [game_id], [room_code], [name], [status], [mode], [min_bet], [max_bet], [max_players], [created_at]) VALUES (7, 1, N'T07', N'Diamond VIP', N'ACTIVE', N'CHIP', 1000, 200000, 100, CAST(N'2026-03-17T14:20:07.6020000' AS DateTime2))
INSERT [game].[game_rooms] ([id], [game_id], [room_code], [name], [status], [mode], [min_bet], [max_bet], [max_players], [created_at]) VALUES (8, 1, N'T08', N'Unlimited VIP', N'ACTIVE', N'CHIP', 5000, 500000, 80, CAST(N'2026-03-17T14:20:07.6030000' AS DateTime2))
SET IDENTITY_INSERT [game].[game_rooms] OFF
GO
SET IDENTITY_INSERT [game].[game_rule_bindings] ON 

INSERT [game].[game_rule_bindings] ([id], [game_id], [room_id], [ruleset_id], [odds_profile_id], [created_at]) VALUES (1, 4, NULL, 1, NULL, CAST(N'2026-03-02T04:26:51.8970000' AS DateTime2))
INSERT [game].[game_rule_bindings] ([id], [game_id], [room_id], [ruleset_id], [odds_profile_id], [created_at]) VALUES (2, 1, NULL, 2, NULL, CAST(N'2026-03-17T14:20:07.6060000' AS DateTime2))
INSERT [game].[game_rule_bindings] ([id], [game_id], [room_id], [ruleset_id], [odds_profile_id], [created_at]) VALUES (3, 1, 2, 3, NULL, CAST(N'2026-03-17T14:20:07.6060000' AS DateTime2))
INSERT [game].[game_rule_bindings] ([id], [game_id], [room_id], [ruleset_id], [odds_profile_id], [created_at]) VALUES (4, 1, 3, 4, NULL, CAST(N'2026-03-17T14:20:07.6070000' AS DateTime2))
SET IDENTITY_INSERT [game].[game_rule_bindings] OFF
GO
SET IDENTITY_INSERT [game].[game_rule_sets] ON 

INSERT [game].[game_rule_sets] ([id], [game_id], [version], [config_json], [is_active], [created_at]) VALUES (1, 4, 1, N'{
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
}', 1, CAST(N'2026-03-02T04:26:51.8930000' AS DateTime2))
INSERT [game].[game_rule_sets] ([id], [game_id], [version], [config_json], [is_active], [created_at]) VALUES (2, 1, 1, N'{
  "engine":"BACCARAT_AI_LIVE",
  "variant":"CLASSIC_COMMISSION",
  "tableView":"LIVE_DEALER",
  "studio":"AI_STUDIO_A",
  "currency":"CHIP",
  "shoe":{
    "decks":8,
    "burnCard":true,
    "cutCardDepth":14,
    "shuffleMode":"AUTO_AFTER_CUT_CARD"
  },
  "phaseSeconds":{
    "betting":18,
    "noMoreBet":3,
    "dealing":10,
    "reveal":4,
    "settlement":4
  },
  "roadmaps":["BEAD_PLATE","BIG_ROAD","BIG_EYE_ROAD","SMALL_ROAD","COCKROACH_PIG"],
  "betSpots":[
    {"code":"PLAYER","label":"Player","odds":1.0},
    {"code":"BANKER","label":"Banker","odds":0.95},
    {"code":"TIE","label":"Tie","odds":8.0},
    {"code":"PLAYER_PAIR","label":"Player Pair","odds":11.0},
    {"code":"BANKER_PAIR","label":"Banker Pair","odds":11.0},
    {"code":"EITHER_PAIR","label":"Either Pair","odds":5.0}
  ],
  "notes":"Chuẩn baccarat phổ biến cho lobby live premium. JSON này dùng để cấu hình hiển thị/admin; engine tính toán sẽ viết ở backend."
}', 1, CAST(N'2026-03-17T14:20:07.6030000' AS DateTime2))
INSERT [game].[game_rule_sets] ([id], [game_id], [version], [config_json], [is_active], [created_at]) VALUES (3, 1, 2, N'{
  "engine":"BACCARAT_AI_LIVE",
  "variant":"SPEED_BACCARAT",
  "tableView":"LIVE_DEALER",
  "studio":"AI_STUDIO_SPEED",
  "currency":"CHIP",
  "shoe":{
    "decks":8,
    "burnCard":true,
    "cutCardDepth":12,
    "shuffleMode":"AUTO_AFTER_CUT_CARD"
  },
  "phaseSeconds":{
    "betting":12,
    "noMoreBet":2,
    "dealing":8,
    "reveal":3,
    "settlement":3
  },
  "roadmaps":["BEAD_PLATE","BIG_ROAD","BIG_EYE_ROAD","SMALL_ROAD","COCKROACH_PIG"],
  "betSpots":[
    {"code":"PLAYER","label":"Player","odds":1.0},
    {"code":"BANKER","label":"Banker","odds":0.95},
    {"code":"TIE","label":"Tie","odds":8.0},
    {"code":"PLAYER_PAIR","label":"Player Pair","odds":11.0},
    {"code":"BANKER_PAIR","label":"Banker Pair","odds":11.0}
  ],
  "notes":"Biến thể tốc độ cao, cửa phụ rút gọn để vòng cược ngắn hơn."
}', 1, CAST(N'2026-03-17T14:20:07.6050000' AS DateTime2))
INSERT [game].[game_rule_sets] ([id], [game_id], [version], [config_json], [is_active], [created_at]) VALUES (4, 1, 3, N'{
  "engine":"BACCARAT_AI_LIVE",
  "variant":"NO_COMMISSION",
  "tableView":"LIVE_DEALER",
  "studio":"AI_STUDIO_NC",
  "currency":"CHIP",
  "shoe":{
    "decks":8,
    "burnCard":true,
    "cutCardDepth":14,
    "shuffleMode":"AUTO_AFTER_CUT_CARD"
  },
  "phaseSeconds":{
    "betting":16,
    "noMoreBet":3,
    "dealing":10,
    "reveal":4,
    "settlement":4
  },
  "roadmaps":["BEAD_PLATE","BIG_ROAD","BIG_EYE_ROAD","SMALL_ROAD","COCKROACH_PIG"],
  "betSpots":[
    {"code":"PLAYER","label":"Player","odds":1.0},
    {"code":"BANKER","label":"Banker","odds":1.0},
    {"code":"TIE","label":"Tie","odds":8.0},
    {"code":"PLAYER_PAIR","label":"Player Pair","odds":11.0},
    {"code":"BANKER_PAIR","label":"Banker Pair","odds":11.0}
  ],
  "specialRules":{
    "bankerWinTotal6Pays":0.5,
    "otherBankerWinsPay":1.0
  },
  "notes":"Biến thể không hoa hồng: Banker thắng bằng 6 trả 0.5, còn lại trả 1.0."
}', 1, CAST(N'2026-03-17T14:20:07.6050000' AS DateTime2))
SET IDENTITY_INSERT [game].[game_rule_sets] OFF
GO
INSERT [game].[game_tag_map] ([game_id], [tag_id]) VALUES (1, 1)
INSERT [game].[game_tag_map] ([game_id], [tag_id]) VALUES (1, 2)
INSERT [game].[game_tag_map] ([game_id], [tag_id]) VALUES (4, 2)
INSERT [game].[game_tag_map] ([game_id], [tag_id]) VALUES (5, 2)
GO
SET IDENTITY_INSERT [game].[game_tags] ON 

INSERT [game].[game_tags] ([id], [code], [name], [active]) VALUES (1, N'HOT', N'Hot', 1)
INSERT [game].[game_tags] ([id], [code], [name], [active]) VALUES (2, N'NEW', N'New', 1)
INSERT [game].[game_tags] ([id], [code], [name], [active]) VALUES (3, N'JACKPOT', N'Jackpot', 1)
SET IDENTITY_INSERT [game].[game_tags] OFF
GO
SET IDENTITY_INSERT [game].[game_types] ON 

INSERT [game].[game_types] ([id], [code], [name], [description], [is_active]) VALUES (1, N'BACCARAT', N'Baccarat', N'Room-based baccarat engine (simulation)', 1)
INSERT [game].[game_types] ([id], [code], [name], [description], [is_active]) VALUES (2, N'TAIXIU', N'Tài Xỉu (Sic Bo)', N'Round-based dice engine (simulation)', 1)
INSERT [game].[game_types] ([id], [code], [name], [description], [is_active]) VALUES (3, N'SLOTS_MAHJONG', N'Slots - Đường mạt chược', N'Slot machine engine with optional jackpot (simulation)', 1)
INSERT [game].[game_types] ([id], [code], [name], [description], [is_active]) VALUES (4, N'SLOTS_QC', N'Slots - Quyết chiến', N'RNG slot engine - 3600 ways + cascade + free spins (simulation)', 1)
INSERT [game].[game_types] ([id], [code], [name], [description], [is_active]) VALUES (5, N'HILO_DT', N'HiLo điện tử', N'HiLo lật bài điện tử', 1)
SET IDENTITY_INSERT [game].[game_types] OFF
GO
SET IDENTITY_INSERT [game].[games] ON 

INSERT [game].[games] ([id], [code], [name], [thumbnail_url], [banner_url], [category_id], [provider_id], [game_type_id], [status], [min_bet], [max_bet], [has_demo], [created_at], [updated_at]) VALUES (1, N'BACCARAT_01', N'Baccarat Live - AI Dealer Lobby', N'/client/img/games/baccarat.jpg', N'/client/img/banner/baccarat.jpg', 1, 1, 1, N'ACTIVE', 10, 500000, 1, CAST(N'2026-03-02T04:26:51.8710000' AS DateTime2), CAST(N'2026-03-17T14:22:06.4940000' AS DateTime2))
INSERT [game].[games] ([id], [code], [name], [thumbnail_url], [banner_url], [category_id], [provider_id], [game_type_id], [status], [min_bet], [max_bet], [has_demo], [created_at], [updated_at]) VALUES (2, N'TAIXIU_01', N'Tài Xỉu', N'/client/img/games/taixiu.jpg', N'/client/img/banner/taixiu.jpg', 1, 1, 2, N'ACTIVE', 10, 50000, 1, CAST(N'2026-03-02T04:26:51.8710000' AS DateTime2), NULL)
INSERT [game].[games] ([id], [code], [name], [thumbnail_url], [banner_url], [category_id], [provider_id], [game_type_id], [status], [min_bet], [max_bet], [has_demo], [created_at], [updated_at]) VALUES (3, N'SLOTS_MJ_01', N'Nổ hũ - Đường mạt chược', N'/client/img/games/slots-mj.jpg', N'/client/img/banner/slots.jpg', 2, 1, 3, N'ACTIVE', 10, 20000, 1, CAST(N'2026-03-02T04:26:51.8710000' AS DateTime2), NULL)
INSERT [game].[games] ([id], [code], [name], [thumbnail_url], [banner_url], [category_id], [provider_id], [game_type_id], [status], [min_bet], [max_bet], [has_demo], [created_at], [updated_at]) VALUES (4, N'QC_01', N'Quyết chiến - 3600 ways', N'/client/img/games/quyet-chien.jpg', NULL, 2, 1, 4, N'ACTIVE', 10, 20000, 1, CAST(N'2026-03-02T04:26:51.8710000' AS DateTime2), NULL)
INSERT [game].[games] ([id], [code], [name], [thumbnail_url], [banner_url], [category_id], [provider_id], [game_type_id], [status], [min_bet], [max_bet], [has_demo], [created_at], [updated_at]) VALUES (5, N'HILO_DT_01', N'HiLo - Lật bài', N'/client/img/games/hilo.jpg', N'/client/img/banner/hilo.jpg', 4, 1, 5, N'ACTIVE', 10, 20000, 1, CAST(N'2026-03-11T17:53:33.4560000' AS DateTime2), NULL)
SET IDENTITY_INSERT [game].[games] OFF
GO
SET IDENTITY_INSERT [game].[jackpot_pools] ON 

INSERT [game].[jackpot_pools] ([id], [game_id], [pool_balance], [contribution_rate], [last_won_at], [updated_at]) VALUES (1, 3, 520, CAST(0.010000 AS Decimal(18, 6)), NULL, CAST(N'2026-03-13T04:06:35.5830000' AS DateTime2))
INSERT [game].[jackpot_pools] ([id], [game_id], [pool_balance], [contribution_rate], [last_won_at], [updated_at]) VALUES (2, 4, 146, CAST(0.010000 AS Decimal(18, 6)), NULL, CAST(N'2026-03-14T12:19:14.0060000' AS DateTime2))
SET IDENTITY_INSERT [game].[jackpot_pools] OFF
GO
SET IDENTITY_INSERT [payment].[deposit_orders] ON 

INSERT [payment].[deposit_orders] ([id], [user_id], [package_id], [order_code], [amount], [status], [gateway], [created_at], [completed_at], [selected_promotion_id], [vnp_transaction_no], [bank_code], [pay_date]) VALUES (1, 1, 1, N'DEP177348846156656F8766E', CAST(100000.00 AS Decimal(18, 2)), N'PENDING', N'VNPAY_SANDBOX', CAST(N'2026-03-14T18:41:01.5680000' AS DateTime2), NULL, NULL, NULL, NULL, NULL)
SET IDENTITY_INSERT [payment].[deposit_orders] OFF
GO
SET IDENTITY_INSERT [payment].[deposit_packages] ON 

INSERT [payment].[deposit_packages] ([id], [code], [name], [price_amount], [chip_amount], [bonus_chip], [is_active], [created_at]) VALUES (1, N'PKG_100K', N'Gói 100K', CAST(100000.00 AS Decimal(18, 2)), 10000, 0, 1, CAST(N'2026-03-02T04:26:51.8690000' AS DateTime2))
INSERT [payment].[deposit_packages] ([id], [code], [name], [price_amount], [chip_amount], [bonus_chip], [is_active], [created_at]) VALUES (2, N'PKG_200K', N'Gói 200K', CAST(200000.00 AS Decimal(18, 2)), 21000, 1000, 1, CAST(N'2026-03-02T04:26:51.8690000' AS DateTime2))
INSERT [payment].[deposit_packages] ([id], [code], [name], [price_amount], [chip_amount], [bonus_chip], [is_active], [created_at]) VALUES (3, N'PKG_500K', N'Gói 500K', CAST(500000.00 AS Decimal(18, 2)), 55000, 5000, 1, CAST(N'2026-03-02T04:26:51.8690000' AS DateTime2))
SET IDENTITY_INSERT [payment].[deposit_packages] OFF
GO
SET IDENTITY_INSERT [payment].[payment_gateway_configs] ON 

INSERT [payment].[payment_gateway_configs] ([id], [gateway], [mode], [merchant_code], [secret], [return_url], [ipn_url], [created_at]) VALUES (1, N'VNPAY', N'SANDBOX', N'DGU6D1QC', N'V94O4DGBQAOU1V3O6YXAK41Z5ZS7G7MJ', N'http://localhost:8080/payment/vnpay/return', N'http://localhost:8080/payment/vnpay/ipn', CAST(N'2026-03-13T03:35:33.3560000' AS DateTime2))
SET IDENTITY_INSERT [payment].[payment_gateway_configs] OFF
GO
SET IDENTITY_INSERT [payment].[withdraw_channels] ON 

INSERT [payment].[withdraw_channels] ([id], [code], [name], [is_active]) VALUES (1, N'BANK', N'Bank (mock)', 1)
INSERT [payment].[withdraw_channels] ([id], [code], [name], [is_active]) VALUES (2, N'EWALLET', N'E-Wallet (mock)', 1)
INSERT [payment].[withdraw_channels] ([id], [code], [name], [is_active]) VALUES (3, N'USDT', N'USDT (mock)', 0)
SET IDENTITY_INSERT [payment].[withdraw_channels] OFF
GO
INSERT [promo].[user_vip] ([user_id], [vip_tier_id], [vip_points], [updated_at]) VALUES (1, 5, 0, CAST(N'2026-03-11T03:42:18.9940000' AS DateTime2))
GO
SET IDENTITY_INSERT [promo].[vip_tiers] ON 

INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (1, N'BRONZE', N'Bronze', 0, N'{"withdrawDailyLimit":10000,"bonusRate":0.00}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (2, N'SILVER', N'Silver', 1000, N'{"withdrawDailyLimit":30000,"bonusRate":0.01}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (3, N'GOLD', N'Gold', 5000, N'{"withdrawDailyLimit":80000,"bonusRate":0.02}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (4, N'PLATINUM', N'Platinum', 20000, N'{"withdrawDailyLimit":200000,"bonusRate":0.03}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (5, N'VIP0', N'VIP0', 0, N'{"withdrawDailyLimit":10000,"bonusRate":0.0000,"minDeposit":0,"minBet":0}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (6, N'VIP1', N'VIP1', 100, N'{"withdrawDailyLimit":20000,"bonusRate":0.0020,"minDeposit":100000,"minBet":200000}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (7, N'VIP10', N'VIP10', 500000, N'{"withdrawDailyLimit":2000000,"bonusRate":0.0300,"minDeposit":3000000000,"minBet":6000000000}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (8, N'VIP2', N'VIP2', 300, N'{"withdrawDailyLimit":30000,"bonusRate":0.0030,"minDeposit":300000,"minBet":600000}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (9, N'VIP3', N'VIP3', 800, N'{"withdrawDailyLimit":50000,"bonusRate":0.0040,"minDeposit":1000000,"minBet":2000000}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (10, N'VIP4', N'VIP4', 2000, N'{"withdrawDailyLimit":80000,"bonusRate":0.0060,"minDeposit":3000000,"minBet":6000000}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (11, N'VIP5', N'VIP5', 6000, N'{"withdrawDailyLimit":120000,"bonusRate":0.0080,"minDeposit":10000000,"minBet":20000000}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (12, N'VIP6', N'VIP6', 15000, N'{"withdrawDailyLimit":200000,"bonusRate":0.0100,"minDeposit":30000000,"minBet":60000000}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (13, N'VIP7', N'VIP7', 40000, N'{"withdrawDailyLimit":350000,"bonusRate":0.0120,"minDeposit":100000000,"minBet":200000000}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (14, N'VIP8', N'VIP8', 90000, N'{"withdrawDailyLimit":600000,"bonusRate":0.0150,"minDeposit":300000000,"minBet":600000000}')
INSERT [promo].[vip_tiers] ([id], [code], [name], [min_points], [benefits_json]) VALUES (15, N'VIP9', N'VIP9', 200000, N'{"withdrawDailyLimit":1000000,"bonusRate":0.0200,"minDeposit":1000000000,"minBet":2000000000}')
SET IDENTITY_INSERT [promo].[vip_tiers] OFF
GO
SET IDENTITY_INSERT [risk].[risk_rules] ON 

INSERT [risk].[risk_rules] ([id], [code], [name], [thumbnail_url], [banner_url], [params_json], [is_active]) VALUES (1, N'WITHDRAW_DAILY_LIMIT', N'Withdraw daily limit exceeded', NULL, NULL, N'{"thresholdChip":100000}', 1)
INSERT [risk].[risk_rules] ([id], [code], [name], [thumbnail_url], [banner_url], [params_json], [is_active]) VALUES (2, N'LOGIN_FAIL_BURST', N'Many login failures', NULL, NULL, N'{"count":5,"windowMin":10}', 1)
SET IDENTITY_INSERT [risk].[risk_rules] OFF
GO
SET IDENTITY_INSERT [wallet].[wallet_ledger_entries] ON 

INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (1, 1, N'BONUS', N'CREDIT', 10000, N'AUTH', 1, N'WELCOME_BONUS_1', CAST(N'2026-03-05T15:57:18.4550000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (2, 1, N'BET', N'DEBIT', 2000, N'BET', 1, N'QC_BET_1', CAST(N'2026-03-05T15:57:29.4080000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (3, 1, N'WIN', N'CREDIT', 10000000, N'ROUND', 1, N'QC_WIN_1', CAST(N'2026-03-05T15:57:29.4100000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (4, 1, N'BET', N'DEBIT', 2000, N'BET', 2, N'QC_BET_2', CAST(N'2026-03-05T15:57:31.4420000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (5, 1, N'WIN', N'CREDIT', 836000, N'ROUND', 2, N'QC_WIN_2', CAST(N'2026-03-05T15:57:31.4440000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (6, 1, N'BET', N'DEBIT', 2000, N'BET', 3, N'QC_BET_3', CAST(N'2026-03-05T15:57:33.0860000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (7, 1, N'WIN', N'CREDIT', 96000, N'ROUND', 3, N'QC_WIN_3', CAST(N'2026-03-05T15:57:33.0870000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (8, 1, N'BET', N'DEBIT', 2000, N'BET', 4, N'QC_BET_4', CAST(N'2026-03-05T15:57:34.9820000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (9, 1, N'BET', N'DEBIT', 2000, N'BET', 5, N'QC_BET_5', CAST(N'2026-03-05T15:57:36.8040000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (10, 1, N'WIN', N'CREDIT', 1064000, N'ROUND', 5, N'QC_WIN_5', CAST(N'2026-03-05T15:57:36.8060000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (11, 1, N'BET', N'DEBIT', 2000, N'BET', 6, N'BET_6', CAST(N'2026-03-09T03:10:20.9380000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (12, 1, N'WIN', N'CREDIT', 440, N'ROUND', 6, N'WIN_6', CAST(N'2026-03-09T03:10:20.9600000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (13, 1, N'BET', N'DEBIT', 2000, N'BET', 7, N'BET_7', CAST(N'2026-03-09T03:10:30.3620000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (14, 1, N'WIN', N'CREDIT', 530, N'ROUND', 7, N'WIN_7', CAST(N'2026-03-09T03:10:30.3720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (15, 1, N'BET', N'DEBIT', 2000, N'BET', 8, N'BET_8', CAST(N'2026-03-09T03:10:39.6530000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (16, 1, N'WIN', N'CREDIT', 100, N'ROUND', 8, N'WIN_8', CAST(N'2026-03-09T03:10:39.6550000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (17, 1, N'BET', N'DEBIT', 2000, N'BET', 9, N'BET_9', CAST(N'2026-03-09T03:10:53.4170000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (18, 1, N'WIN', N'CREDIT', 1090, N'ROUND', 9, N'WIN_9', CAST(N'2026-03-09T03:10:53.4190000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (19, 1, N'BET', N'DEBIT', 2000, N'BET', 10, N'BET_10', CAST(N'2026-03-09T03:11:06.2940000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (20, 1, N'WIN', N'CREDIT', 33900, N'ROUND', 10, N'WIN_10', CAST(N'2026-03-09T03:11:06.2990000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (21, 1, N'BET', N'DEBIT', 2000, N'BET', 11, N'QC_BET_11', CAST(N'2026-03-09T03:11:14.9170000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (22, 1, N'WIN', N'CREDIT', 488000, N'ROUND', 11, N'QC_WIN_11', CAST(N'2026-03-09T03:11:14.9210000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (23, 1, N'BET', N'DEBIT', 2000, N'BET', 12, N'QC_BET_12', CAST(N'2026-03-09T03:11:16.8090000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (24, 1, N'WIN', N'CREDIT', 32000, N'ROUND', 12, N'QC_WIN_12', CAST(N'2026-03-09T03:11:16.8110000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (25, 1, N'BET', N'DEBIT', 2000, N'BET', 13, N'QC_BET_13', CAST(N'2026-03-09T03:11:18.7070000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (26, 1, N'WIN', N'CREDIT', 8000, N'ROUND', 13, N'QC_WIN_13', CAST(N'2026-03-09T03:11:18.7080000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (27, 1, N'BET', N'DEBIT', 2000, N'BET', 14, N'QC_BET_14', CAST(N'2026-03-09T03:11:20.4710000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (28, 1, N'WIN', N'CREDIT', 64000, N'ROUND', 14, N'QC_WIN_14', CAST(N'2026-03-09T03:11:20.4720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (29, 1, N'BET', N'DEBIT', 2000, N'BET', 15, N'QC_BET_15', CAST(N'2026-03-09T03:11:23.9100000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (30, 1, N'WIN', N'CREDIT', 140000, N'ROUND', 15, N'QC_WIN_15', CAST(N'2026-03-09T03:11:23.9100000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (31, 1, N'BET', N'DEBIT', 40000, N'BET', 16, N'BET_16', CAST(N'2026-03-09T04:51:44.5600000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (32, 1, N'WIN', N'CREDIT', 436000, N'ROUND', 16, N'WIN_16', CAST(N'2026-03-09T04:51:44.5800000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (33, 1, N'WIN', N'CREDIT', 397600, N'ROUND', 17, N'WIN_17', CAST(N'2026-03-09T04:52:10.1010000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (34, 1, N'WIN', N'CREDIT', 12800, N'ROUND', 19, N'WIN_19', CAST(N'2026-03-09T04:52:26.9720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (35, 1, N'WIN', N'CREDIT', 16400, N'ROUND', 20, N'WIN_20', CAST(N'2026-03-09T04:52:32.5550000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (36, 1, N'WIN', N'CREDIT', 6800, N'ROUND', 21, N'WIN_21', CAST(N'2026-03-09T04:52:38.1340000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (37, 1, N'WIN', N'CREDIT', 22800, N'ROUND', 23, N'WIN_23', CAST(N'2026-03-09T04:52:45.5730000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (38, 1, N'WIN', N'CREDIT', 26400, N'ROUND', 24, N'WIN_24', CAST(N'2026-03-09T04:52:50.1720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (39, 1, N'WIN', N'CREDIT', 60400, N'ROUND', 25, N'WIN_25', CAST(N'2026-03-09T04:52:55.7010000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (40, 1, N'WIN', N'CREDIT', 21200, N'ROUND', 26, N'WIN_26', CAST(N'2026-03-09T04:53:03.1300000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (41, 1, N'WIN', N'CREDIT', 39200, N'ROUND', 27, N'WIN_27', CAST(N'2026-03-09T04:53:08.7000000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (42, 1, N'WIN', N'CREDIT', 58400, N'ROUND', 28, N'WIN_28', CAST(N'2026-03-09T04:53:16.0950000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (43, 1, N'WIN', N'CREDIT', 160000, N'ROUND', 29, N'WIN_29', CAST(N'2026-03-09T04:53:36.4420000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (44, 1, N'WIN', N'CREDIT', 18400, N'ROUND', 30, N'WIN_30', CAST(N'2026-03-09T04:53:47.4890000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (45, 1, N'WIN', N'CREDIT', 11200, N'ROUND', 31, N'WIN_31', CAST(N'2026-03-09T04:53:52.0660000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (46, 1, N'WIN', N'CREDIT', 465600, N'ROUND', 32, N'WIN_32', CAST(N'2026-03-09T04:53:56.7200000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (47, 1, N'WIN', N'CREDIT', 184000, N'ROUND', 33, N'WIN_33', CAST(N'2026-03-09T04:54:17.9810000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (48, 1, N'WIN', N'CREDIT', 13600, N'ROUND', 34, N'WIN_34', CAST(N'2026-03-09T04:54:37.6770000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (49, 1, N'WIN', N'CREDIT', 62400, N'ROUND', 35, N'WIN_35', CAST(N'2026-03-09T04:54:43.2330000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (50, 1, N'WIN', N'CREDIT', 52800, N'ROUND', 36, N'WIN_36', CAST(N'2026-03-09T04:54:49.7740000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (51, 1, N'WIN', N'CREDIT', 21200, N'ROUND', 38, N'WIN_38', CAST(N'2026-03-09T04:54:59.0630000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (52, 1, N'BET', N'DEBIT', 2000, N'BET', 39, N'QC_BET_39', CAST(N'2026-03-09T04:56:24.7490000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (53, 1, N'WIN', N'CREDIT', 444000, N'ROUND', 39, N'QC_WIN_39', CAST(N'2026-03-09T04:56:24.7510000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (54, 1, N'BET', N'DEBIT', 2000, N'BET', 40, N'QC_BET_40', CAST(N'2026-03-09T04:56:27.8690000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (55, 1, N'WIN', N'CREDIT', 296000, N'ROUND', 40, N'QC_WIN_40', CAST(N'2026-03-09T04:56:27.8700000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (56, 1, N'BET', N'DEBIT', 2000, N'BET', 41, N'QC_BET_41', CAST(N'2026-03-09T04:56:30.2000000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (57, 1, N'WIN', N'CREDIT', 2752000, N'ROUND', 41, N'QC_WIN_41', CAST(N'2026-03-09T04:56:30.2010000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (58, 1, N'BET', N'DEBIT', 2000, N'BET', 42, N'QC_BET_42', CAST(N'2026-03-09T04:56:32.3250000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (59, 1, N'WIN', N'CREDIT', 32000, N'ROUND', 42, N'QC_WIN_42', CAST(N'2026-03-09T04:56:32.3270000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (60, 1, N'BET', N'DEBIT', 2000, N'BET', 43, N'QC_BET_43', CAST(N'2026-03-09T04:56:35.4640000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (61, 1, N'WIN', N'CREDIT', 4796000, N'ROUND', 43, N'QC_WIN_43', CAST(N'2026-03-09T04:56:35.4650000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (62, 1, N'BET', N'DEBIT', 2000, N'BET', 44, N'QC_BET_44', CAST(N'2026-03-09T04:56:40.7250000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (63, 1, N'WIN', N'CREDIT', 896000, N'ROUND', 44, N'QC_WIN_44', CAST(N'2026-03-09T04:56:40.7260000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (64, 1, N'BET', N'DEBIT', 2000, N'BET', 45, N'QC_BET_45', CAST(N'2026-03-09T04:56:42.8190000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (65, 1, N'WIN', N'CREDIT', 90000, N'ROUND', 45, N'QC_WIN_45', CAST(N'2026-03-09T04:56:42.8200000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (66, 1, N'BET', N'DEBIT', 2000, N'BET', 46, N'QC_BET_46', CAST(N'2026-03-09T04:56:44.8440000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (67, 1, N'WIN', N'CREDIT', 80000, N'ROUND', 46, N'QC_WIN_46', CAST(N'2026-03-09T04:56:44.8450000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (68, 1, N'BET', N'DEBIT', 2000, N'BET', 47, N'QC_BET_47', CAST(N'2026-03-09T04:57:02.5250000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (69, 1, N'WIN', N'CREDIT', 788000, N'ROUND', 47, N'QC_WIN_47', CAST(N'2026-03-09T04:57:02.5260000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (70, 1, N'BET', N'DEBIT', 2000, N'BET', 48, N'QC_BET_48', CAST(N'2026-03-09T04:57:30.7590000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (71, 1, N'BET', N'DEBIT', 2000, N'BET', 49, N'QC_BET_49', CAST(N'2026-03-09T04:57:32.8380000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (72, 1, N'WIN', N'CREDIT', 4104000, N'ROUND', 49, N'QC_WIN_49', CAST(N'2026-03-09T04:57:32.8400000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (73, 1, N'BET', N'DEBIT', 2000, N'BET', 50, N'QC_BET_50', CAST(N'2026-03-09T04:57:54.6420000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (74, 1, N'BET', N'DEBIT', 20000, N'BET', 51, N'QC_BET_51', CAST(N'2026-03-11T13:34:24.7980000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (75, 1, N'WIN', N'CREDIT', 14840000, N'ROUND', 51, N'QC_WIN_51', CAST(N'2026-03-11T13:34:24.8030000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (76, 1, N'BET', N'DEBIT', 20000, N'BET', 52, N'QC_BET_52', CAST(N'2026-03-11T13:34:27.8680000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (77, 1, N'WIN', N'CREDIT', 8920000, N'ROUND', 52, N'QC_WIN_52', CAST(N'2026-03-11T13:34:27.8700000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (78, 1, N'BET', N'DEBIT', 20000, N'BET', 53, N'QC_BET_53', CAST(N'2026-03-11T13:34:29.8410000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (79, 1, N'WIN', N'CREDIT', 1680000, N'ROUND', 53, N'QC_WIN_53', CAST(N'2026-03-11T13:34:29.8420000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (80, 1, N'BET', N'DEBIT', 20000, N'BET', 54, N'QC_BET_54', CAST(N'2026-03-11T13:34:31.7620000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (81, 1, N'BET', N'DEBIT', 20000, N'BET', 55, N'QC_BET_55', CAST(N'2026-03-11T13:34:34.1480000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (82, 1, N'WIN', N'CREDIT', 4560000, N'ROUND', 55, N'QC_WIN_55', CAST(N'2026-03-11T13:34:34.1500000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (83, 1, N'BET', N'DEBIT', 20000, N'BET', 56, N'QC_BET_56', CAST(N'2026-03-11T13:34:36.1600000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (84, 1, N'WIN', N'CREDIT', 8740000, N'ROUND', 56, N'QC_WIN_56', CAST(N'2026-03-11T13:34:36.1620000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (85, 1, N'BET', N'DEBIT', 2000, N'BET', 57, N'QC_BET_57', CAST(N'2026-03-11T13:36:14.1500000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (86, 1, N'WIN', N'CREDIT', 68000, N'ROUND', 57, N'QC_WIN_57', CAST(N'2026-03-11T13:36:14.1510000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (87, 1, N'BET', N'DEBIT', 2000, N'BET', 58, N'QC_BET_58', CAST(N'2026-03-11T13:36:16.3680000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (88, 1, N'WIN', N'CREDIT', 152000, N'ROUND', 58, N'QC_WIN_58', CAST(N'2026-03-11T13:36:16.3690000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (89, 1, N'BET', N'DEBIT', 2000, N'BET', 357, N'BET_357', CAST(N'2026-03-13T04:06:35.5740000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (90, 1, N'WIN', N'CREDIT', 120, N'ROUND', 357, N'WIN_357', CAST(N'2026-03-13T04:06:35.5890000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (91, 1, N'BET', N'DEBIT', 2, N'BET', 358, N'BET_358', CAST(N'2026-03-13T04:08:38.1350000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (92, 1, N'BET', N'DEBIT', 2, N'BET', 359, N'BET_359', CAST(N'2026-03-13T04:08:42.8240000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (93, 1, N'BET', N'DEBIT', 1, N'BET', 360, N'BET_360', CAST(N'2026-03-13T04:13:19.6930000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (94, 1, N'WIN', N'CREDIT', 1, N'ROUND', 360, N'WIN_360', CAST(N'2026-03-13T04:13:19.7130000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (95, 1, N'BET', N'DEBIT', 1, N'BET', 361, N'BET_361', CAST(N'2026-03-13T04:44:30.5310000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (96, 1, N'BET', N'DEBIT', 1, N'BET', 362, N'BET_362', CAST(N'2026-03-13T04:44:34.2420000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (97, 1, N'WIN', N'CREDIT', 8, N'ROUND', 362, N'WIN_362', CAST(N'2026-03-13T04:44:34.2480000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (98, 1, N'BET', N'DEBIT', 1, N'BET', 363, N'QC_BET_363', CAST(N'2026-03-13T04:48:21.1440000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (99, 1, N'WIN', N'CREDIT', 1, N'ROUND', 363, N'QC_WIN_363', CAST(N'2026-03-13T04:48:21.1580000' AS DateTime2))
GO
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (100, 1, N'BET', N'DEBIT', 100, N'BET', 364, N'QC_BET_364', CAST(N'2026-03-13T04:48:56.1190000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (101, 1, N'WIN', N'CREDIT', 100, N'ROUND', 364, N'QC_WIN_364', CAST(N'2026-03-13T04:48:56.1330000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (102, 1, N'BET', N'DEBIT', 100, N'BET', 365, N'QC_BET_365', CAST(N'2026-03-13T04:49:01.0570000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (103, 1, N'BET', N'DEBIT', 100, N'BET', 366, N'QC_BET_366', CAST(N'2026-03-13T04:49:02.9060000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (104, 1, N'BET', N'DEBIT', 100, N'BET', 367, N'QC_BET_367', CAST(N'2026-03-13T04:49:04.8280000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (105, 1, N'WIN', N'CREDIT', 40, N'ROUND', 367, N'QC_WIN_367', CAST(N'2026-03-13T04:49:04.8350000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (106, 1, N'BET', N'DEBIT', 100, N'BET', 368, N'QC_BET_368', CAST(N'2026-03-13T04:49:26.3140000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (107, 1, N'WIN', N'CREDIT', 180, N'ROUND', 368, N'QC_WIN_368', CAST(N'2026-03-13T04:49:26.3300000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (108, 1, N'BET', N'DEBIT', 100, N'BET', 369, N'QC_BET_369', CAST(N'2026-03-13T04:49:30.2760000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (109, 1, N'WIN', N'CREDIT', 160, N'ROUND', 370, N'QC_WIN_370', CAST(N'2026-03-13T04:49:43.9190000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (110, 1, N'WIN', N'CREDIT', 400, N'ROUND', 372, N'QC_WIN_372', CAST(N'2026-03-13T04:49:52.5360000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (111, 1, N'WIN', N'CREDIT', 1280, N'ROUND', 373, N'QC_WIN_373', CAST(N'2026-03-13T04:49:56.4720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (112, 1, N'WIN', N'CREDIT', 640, N'ROUND', 374, N'QC_WIN_374', CAST(N'2026-03-13T04:50:04.2200000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (113, 1, N'WIN', N'CREDIT', 1520, N'ROUND', 376, N'QC_WIN_376', CAST(N'2026-03-13T04:50:11.0910000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (114, 1, N'WIN', N'CREDIT', 640, N'ROUND', 377, N'QC_WIN_377', CAST(N'2026-03-13T04:50:22.1320000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (115, 1, N'WIN', N'CREDIT', 320, N'ROUND', 378, N'QC_WIN_378', CAST(N'2026-03-13T04:50:25.7450000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (116, 1, N'WIN', N'CREDIT', 160, N'ROUND', 382, N'QC_WIN_382', CAST(N'2026-03-13T04:50:35.5880000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (117, 1, N'WIN', N'CREDIT', 2560, N'ROUND', 383, N'QC_WIN_383', CAST(N'2026-03-13T04:50:38.6320000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (118, 1, N'WIN', N'CREDIT', 800, N'ROUND', 384, N'QC_WIN_384', CAST(N'2026-03-13T04:50:42.7280000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (119, 1, N'BET', N'DEBIT', 100, N'BET', 385, N'QC_BET_385', CAST(N'2026-03-13T04:50:48.0500000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (120, 1, N'BET', N'DEBIT', 100, N'BET', 386, N'QC_BET_386', CAST(N'2026-03-13T04:50:50.1080000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (121, 1, N'BET', N'DEBIT', 100, N'BET', 387, N'QC_BET_387', CAST(N'2026-03-13T04:50:52.0650000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (122, 1, N'WIN', N'CREDIT', 570, N'ROUND', 387, N'QC_WIN_387', CAST(N'2026-03-13T04:50:52.0680000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (123, 1, N'BET', N'DEBIT', 100, N'BET', 388, N'QC_BET_388', CAST(N'2026-03-13T04:50:54.9370000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (124, 1, N'WIN', N'CREDIT', 220, N'ROUND', 388, N'QC_WIN_388', CAST(N'2026-03-13T04:50:54.9400000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (125, 1, N'BET', N'DEBIT', 100, N'BET', 389, N'QC_BET_389', CAST(N'2026-03-13T04:50:59.4280000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (126, 1, N'BET', N'DEBIT', 100, N'BET', 390, N'QC_BET_390', CAST(N'2026-03-13T04:51:01.6880000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (127, 1, N'WIN', N'CREDIT', 860, N'ROUND', 390, N'QC_WIN_390', CAST(N'2026-03-13T04:51:01.6960000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (128, 1, N'BET', N'DEBIT', 100, N'BET', 391, N'QC_BET_391', CAST(N'2026-03-13T04:51:06.4470000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (129, 1, N'BET', N'DEBIT', 100, N'BET', 392, N'QC_BET_392', CAST(N'2026-03-13T04:51:08.9040000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (130, 1, N'WIN', N'CREDIT', 30, N'ROUND', 392, N'QC_WIN_392', CAST(N'2026-03-13T04:51:08.9080000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (131, 1, N'BET', N'DEBIT', 100, N'BET', 393, N'QC_BET_393', CAST(N'2026-03-13T04:51:57.5320000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (132, 1, N'WIN', N'CREDIT', 20, N'ROUND', 393, N'QC_WIN_393', CAST(N'2026-03-13T04:51:57.5410000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (133, 1, N'BET', N'DEBIT', 100, N'BET', 394, N'QC_BET_394', CAST(N'2026-03-13T04:52:01.7720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (134, 1, N'WIN', N'CREDIT', 220, N'ROUND', 394, N'QC_WIN_394', CAST(N'2026-03-13T04:52:01.7750000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (135, 1, N'BET', N'DEBIT', 100, N'BET', 395, N'QC_BET_395', CAST(N'2026-03-13T04:52:04.6830000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (136, 1, N'WIN', N'CREDIT', 20, N'ROUND', 395, N'QC_WIN_395', CAST(N'2026-03-13T04:52:04.6870000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (137, 1, N'BET', N'DEBIT', 100, N'BET', 396, N'QC_BET_396', CAST(N'2026-03-13T04:52:07.5740000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (138, 1, N'BET', N'DEBIT', 100, N'BET', 397, N'QC_BET_397', CAST(N'2026-03-13T04:52:09.7700000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (139, 1, N'BET', N'DEBIT', 100, N'BET', 398, N'QC_BET_398', CAST(N'2026-03-13T04:52:11.6920000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (140, 1, N'WIN', N'CREDIT', 100, N'ROUND', 398, N'QC_WIN_398', CAST(N'2026-03-13T04:52:11.7000000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (141, 1, N'BET', N'DEBIT', 100, N'BET', 399, N'QC_BET_399', CAST(N'2026-03-13T04:52:14.6400000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (142, 1, N'WIN', N'CREDIT', 140, N'ROUND', 399, N'QC_WIN_399', CAST(N'2026-03-13T04:52:14.6450000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (143, 1, N'BET', N'DEBIT', 100, N'BET', 400, N'QC_BET_400', CAST(N'2026-03-13T04:52:18.1210000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (144, 1, N'WIN', N'CREDIT', 2320, N'ROUND', 400, N'QC_WIN_400', CAST(N'2026-03-13T04:52:18.1250000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (145, 1, N'BET', N'DEBIT', 100, N'BET', 401, N'QC_BET_401', CAST(N'2026-03-13T04:52:21.2210000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (146, 1, N'WIN', N'CREDIT', 40, N'ROUND', 401, N'QC_WIN_401', CAST(N'2026-03-13T04:52:21.2250000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (147, 1, N'BET', N'DEBIT', 1, N'BET', 402, N'QC_BET_402', CAST(N'2026-03-13T04:58:58.0370000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (148, 1, N'WIN', N'CREDIT', 3, N'ROUND', 402, N'QC_WIN_402', CAST(N'2026-03-13T04:58:58.0480000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (149, 1, N'BET', N'DEBIT', 1, N'BET', 403, N'QC_BET_403', CAST(N'2026-03-13T04:59:01.9570000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (150, 1, N'BET', N'DEBIT', 1, N'BET', 404, N'QC_BET_404', CAST(N'2026-03-13T04:59:03.4050000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (151, 1, N'BET', N'DEBIT', 1, N'BET', 405, N'QC_BET_405', CAST(N'2026-03-13T04:59:04.8650000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (152, 1, N'WIN', N'CREDIT', 3, N'ROUND', 405, N'QC_WIN_405', CAST(N'2026-03-13T04:59:04.8710000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (153, 1, N'BET', N'DEBIT', 1, N'BET', 406, N'QC_BET_406', CAST(N'2026-03-13T04:59:08.3070000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (154, 1, N'WIN', N'CREDIT', 1, N'ROUND', 406, N'QC_WIN_406', CAST(N'2026-03-13T04:59:08.3350000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (155, 1, N'BET', N'DEBIT', 1, N'BET', 407, N'QC_BET_407', CAST(N'2026-03-13T04:59:10.8070000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (156, 1, N'BET', N'DEBIT', 1, N'BET', 408, N'QC_BET_408', CAST(N'2026-03-13T04:59:12.2820000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (157, 1, N'WIN', N'CREDIT', 1, N'ROUND', 408, N'QC_WIN_408', CAST(N'2026-03-13T04:59:12.2890000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (158, 1, N'BET', N'DEBIT', 1, N'BET', 409, N'QC_BET_409', CAST(N'2026-03-13T04:59:14.7370000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (159, 1, N'BET', N'DEBIT', 1, N'BET', 410, N'QC_BET_410', CAST(N'2026-03-13T04:59:16.1950000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (160, 1, N'BET', N'DEBIT', 1, N'BET', 411, N'QC_BET_411', CAST(N'2026-03-13T04:59:17.6330000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (161, 1, N'BET', N'DEBIT', 1, N'BET', 412, N'QC_BET_412', CAST(N'2026-03-13T04:59:19.0620000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (162, 2, N'BONUS', N'CREDIT', 10000, N'AUTH', 2, N'WELCOME_BONUS_2', CAST(N'2026-03-14T12:13:08.7940000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (163, 3, N'BONUS', N'CREDIT', 10000, N'AUTH', 3, N'WELCOME_BONUS_3', CAST(N'2026-03-14T12:13:27.0060000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (164, 2, N'BET', N'DEBIT', 1, N'BET', 413, N'QC_BET_413', CAST(N'2026-03-14T12:14:51.8670000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (165, 2, N'BET', N'DEBIT', 1, N'BET', 414, N'QC_BET_414', CAST(N'2026-03-14T12:14:54.0550000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (166, 2, N'WIN', N'CREDIT', 1, N'ROUND', 414, N'QC_WIN_414', CAST(N'2026-03-14T12:14:54.0610000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (167, 2, N'BET', N'DEBIT', 100, N'BET', 415, N'QC_BET_415', CAST(N'2026-03-14T12:14:59.2070000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (168, 2, N'WIN', N'CREDIT', 1480, N'ROUND', 415, N'QC_WIN_415', CAST(N'2026-03-14T12:14:59.2190000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (169, 2, N'BET', N'DEBIT', 100, N'BET', 416, N'QC_BET_416', CAST(N'2026-03-14T12:15:03.7910000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (170, 2, N'WIN', N'CREDIT', 1330, N'ROUND', 416, N'QC_WIN_416', CAST(N'2026-03-14T12:15:03.7970000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (171, 2, N'BET', N'DEBIT', 100, N'BET', 417, N'QC_BET_417', CAST(N'2026-03-14T12:15:09.5390000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (172, 2, N'WIN', N'CREDIT', 80, N'ROUND', 417, N'QC_WIN_417', CAST(N'2026-03-14T12:15:09.5470000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (173, 2, N'BET', N'DEBIT', 100, N'BET', 418, N'QC_BET_418', CAST(N'2026-03-14T12:15:12.4140000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (174, 2, N'WIN', N'CREDIT', 3440, N'ROUND', 418, N'QC_WIN_418', CAST(N'2026-03-14T12:15:12.4190000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (175, 4, N'BONUS', N'CREDIT', 10000, N'AUTH', 4, N'WELCOME_BONUS_4', CAST(N'2026-03-14T12:15:51.8760000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (176, 4, N'BET', N'DEBIT', 100, N'BET', 419, N'QC_BET_419', CAST(N'2026-03-14T12:16:04.3740000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (177, 4, N'BET', N'DEBIT', 100, N'BET', 420, N'QC_BET_420', CAST(N'2026-03-14T12:16:06.4840000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (178, 4, N'BET', N'DEBIT', 100, N'BET', 421, N'QC_BET_421', CAST(N'2026-03-14T12:16:08.3870000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (179, 4, N'BET', N'DEBIT', 100, N'BET', 422, N'QC_BET_422', CAST(N'2026-03-14T12:16:10.5140000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (180, 4, N'WIN', N'CREDIT', 100, N'ROUND', 422, N'QC_WIN_422', CAST(N'2026-03-14T12:16:10.5180000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (181, 4, N'BET', N'DEBIT', 100, N'BET', 423, N'QC_BET_423', CAST(N'2026-03-14T12:16:13.8750000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (182, 4, N'BET', N'DEBIT', 100, N'BET', 424, N'QC_BET_424', CAST(N'2026-03-14T12:16:15.9570000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (183, 4, N'BET', N'DEBIT', 100, N'BET', 425, N'QC_BET_425', CAST(N'2026-03-14T12:16:17.8270000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (184, 4, N'WIN', N'CREDIT', 1580, N'ROUND', 425, N'QC_WIN_425', CAST(N'2026-03-14T12:16:17.8310000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (185, 4, N'BET', N'DEBIT', 100, N'BET', 426, N'QC_BET_426', CAST(N'2026-03-14T12:16:20.6720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (186, 4, N'WIN', N'CREDIT', 10, N'ROUND', 426, N'QC_WIN_426', CAST(N'2026-03-14T12:16:20.6760000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (187, 4, N'BET', N'DEBIT', 100, N'BET', 427, N'QC_BET_427', CAST(N'2026-03-14T12:16:23.2560000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (188, 4, N'WIN', N'CREDIT', 280, N'ROUND', 427, N'QC_WIN_427', CAST(N'2026-03-14T12:16:23.2610000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (189, 4, N'BET', N'DEBIT', 100, N'BET', 428, N'QC_BET_428', CAST(N'2026-03-14T12:16:27.1270000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (190, 4, N'BET', N'DEBIT', 100, N'BET', 429, N'QC_BET_429', CAST(N'2026-03-14T12:16:28.5930000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (191, 4, N'WIN', N'CREDIT', 720, N'ROUND', 429, N'QC_WIN_429', CAST(N'2026-03-14T12:16:28.6000000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (192, 4, N'BET', N'DEBIT', 100, N'BET', 430, N'QC_BET_430', CAST(N'2026-03-14T12:16:32.0680000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (193, 4, N'BET', N'DEBIT', 100, N'BET', 431, N'QC_BET_431', CAST(N'2026-03-14T12:16:33.5430000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (194, 4, N'BET', N'DEBIT', 100, N'BET', 432, N'QC_BET_432', CAST(N'2026-03-14T12:16:35.0030000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (195, 4, N'WIN', N'CREDIT', 40, N'ROUND', 432, N'QC_WIN_432', CAST(N'2026-03-14T12:16:35.0260000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (196, 4, N'BET', N'DEBIT', 100, N'BET', 433, N'QC_BET_433', CAST(N'2026-03-14T12:16:37.4940000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (197, 4, N'BET', N'DEBIT', 100, N'BET', 434, N'QC_BET_434', CAST(N'2026-03-14T12:16:38.9400000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (198, 4, N'BET', N'DEBIT', 100, N'BET', 435, N'QC_BET_435', CAST(N'2026-03-14T12:16:40.3850000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (199, 4, N'WIN', N'CREDIT', 1120, N'ROUND', 435, N'QC_WIN_435', CAST(N'2026-03-14T12:16:40.3910000' AS DateTime2))
GO
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (200, 4, N'BET', N'DEBIT', 100, N'BET', 436, N'QC_BET_436', CAST(N'2026-03-14T12:16:42.8410000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (201, 4, N'WIN', N'CREDIT', 760, N'ROUND', 436, N'QC_WIN_436', CAST(N'2026-03-14T12:16:42.8480000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (202, 4, N'BET', N'DEBIT', 100, N'BET', 437, N'QC_BET_437', CAST(N'2026-03-14T12:16:46.2570000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (203, 4, N'BET', N'DEBIT', 100, N'BET', 438, N'QC_BET_438', CAST(N'2026-03-14T12:16:51.2980000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (204, 4, N'BET', N'DEBIT', 100, N'BET', 439, N'QC_BET_439', CAST(N'2026-03-14T12:16:52.7630000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (205, 4, N'WIN', N'CREDIT', 2480, N'ROUND', 439, N'QC_WIN_439', CAST(N'2026-03-14T12:16:52.7670000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (206, 4, N'BET', N'DEBIT', 100, N'BET', 440, N'QC_BET_440', CAST(N'2026-03-14T12:16:57.1540000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (207, 4, N'BET', N'DEBIT', 100, N'BET', 441, N'QC_BET_441', CAST(N'2026-03-14T12:16:58.6040000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (208, 4, N'WIN', N'CREDIT', 40, N'ROUND', 441, N'QC_WIN_441', CAST(N'2026-03-14T12:16:58.6070000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (209, 4, N'BET', N'DEBIT', 100, N'BET', 442, N'QC_BET_442', CAST(N'2026-03-14T12:17:01.0380000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (210, 4, N'BET', N'DEBIT', 100, N'BET', 443, N'QC_BET_443', CAST(N'2026-03-14T12:17:02.4770000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (211, 4, N'BET', N'DEBIT', 100, N'BET', 444, N'QC_BET_444', CAST(N'2026-03-14T12:17:03.9400000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (212, 4, N'BET', N'DEBIT', 100, N'BET', 445, N'QC_BET_445', CAST(N'2026-03-14T12:17:05.3760000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (213, 4, N'BET', N'DEBIT', 100, N'BET', 446, N'QC_BET_446', CAST(N'2026-03-14T12:17:06.8260000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (214, 4, N'WIN', N'CREDIT', 30, N'ROUND', 446, N'QC_WIN_446', CAST(N'2026-03-14T12:17:06.8280000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (215, 4, N'BET', N'DEBIT', 100, N'BET', 447, N'QC_BET_447', CAST(N'2026-03-14T12:17:09.0210000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (216, 4, N'WIN', N'CREDIT', 40, N'ROUND', 447, N'QC_WIN_447', CAST(N'2026-03-14T12:17:09.0240000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (217, 4, N'BET', N'DEBIT', 100, N'BET', 448, N'QC_BET_448', CAST(N'2026-03-14T12:17:10.4370000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (218, 4, N'WIN', N'CREDIT', 80, N'ROUND', 448, N'QC_WIN_448', CAST(N'2026-03-14T12:17:10.4400000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (219, 4, N'BET', N'DEBIT', 100, N'BET', 449, N'QC_BET_449', CAST(N'2026-03-14T12:17:11.8660000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (220, 4, N'WIN', N'CREDIT', 880, N'ROUND', 449, N'QC_WIN_449', CAST(N'2026-03-14T12:17:11.8700000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (221, 4, N'BET', N'DEBIT', 100, N'BET', 450, N'QC_BET_450', CAST(N'2026-03-14T12:17:15.0290000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (222, 4, N'WIN', N'CREDIT', 60, N'ROUND', 450, N'QC_WIN_450', CAST(N'2026-03-14T12:17:15.0320000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (223, 4, N'BET', N'DEBIT', 100, N'BET', 451, N'QC_BET_451', CAST(N'2026-03-14T12:17:16.4300000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (224, 4, N'BET', N'DEBIT', 100, N'BET', 452, N'QC_BET_452', CAST(N'2026-03-14T12:17:17.2520000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (225, 4, N'WIN', N'CREDIT', 70, N'ROUND', 452, N'QC_WIN_452', CAST(N'2026-03-14T12:17:17.2580000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (226, 4, N'BET', N'DEBIT', 100, N'BET', 453, N'QC_BET_453', CAST(N'2026-03-14T12:17:18.6490000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (227, 4, N'WIN', N'CREDIT', 40, N'ROUND', 453, N'QC_WIN_453', CAST(N'2026-03-14T12:17:18.6540000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (228, 4, N'BET', N'DEBIT', 100, N'BET', 454, N'QC_BET_454', CAST(N'2026-03-14T12:17:20.0440000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (229, 4, N'BET', N'DEBIT', 100, N'BET', 455, N'QC_BET_455', CAST(N'2026-03-14T12:17:20.8710000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (230, 4, N'WIN', N'CREDIT', 20, N'ROUND', 455, N'QC_WIN_455', CAST(N'2026-03-14T12:17:20.8780000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (231, 4, N'BET', N'DEBIT', 100, N'BET', 456, N'QC_BET_456', CAST(N'2026-03-14T12:17:22.2950000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (232, 4, N'WIN', N'CREDIT', 120, N'ROUND', 456, N'QC_WIN_456', CAST(N'2026-03-14T12:17:22.2990000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (233, 4, N'BET', N'DEBIT', 100, N'BET', 457, N'QC_BET_457', CAST(N'2026-03-14T12:17:23.7020000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (234, 4, N'BET', N'DEBIT', 100, N'BET', 458, N'QC_BET_458', CAST(N'2026-03-14T12:17:24.5140000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (235, 4, N'BET', N'DEBIT', 100, N'BET', 459, N'QC_BET_459', CAST(N'2026-03-14T12:17:25.3200000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (236, 4, N'BET', N'DEBIT', 100, N'BET', 460, N'QC_BET_460', CAST(N'2026-03-14T12:17:26.1280000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (237, 4, N'WIN', N'CREDIT', 60, N'ROUND', 460, N'QC_WIN_460', CAST(N'2026-03-14T12:17:26.1320000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (238, 4, N'BET', N'DEBIT', 100, N'BET', 461, N'QC_BET_461', CAST(N'2026-03-14T12:17:27.5310000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (239, 4, N'WIN', N'CREDIT', 160, N'ROUND', 461, N'QC_WIN_461', CAST(N'2026-03-14T12:17:27.5370000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (240, 4, N'BET', N'DEBIT', 100, N'BET', 462, N'QC_BET_462', CAST(N'2026-03-14T12:17:28.9420000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (241, 4, N'BET', N'DEBIT', 100, N'BET', 463, N'QC_BET_463', CAST(N'2026-03-14T12:17:29.7650000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (242, 4, N'BET', N'DEBIT', 100, N'BET', 464, N'QC_BET_464', CAST(N'2026-03-14T12:17:30.5790000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (243, 4, N'WIN', N'CREDIT', 1040, N'ROUND', 464, N'QC_WIN_464', CAST(N'2026-03-14T12:17:30.5820000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (244, 4, N'BET', N'DEBIT', 100, N'BET', 465, N'QC_BET_465', CAST(N'2026-03-14T12:17:31.9940000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (245, 4, N'WIN', N'CREDIT', 60, N'ROUND', 465, N'QC_WIN_465', CAST(N'2026-03-14T12:17:31.9970000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (246, 4, N'BET', N'DEBIT', 100, N'BET', 466, N'QC_BET_466', CAST(N'2026-03-14T12:17:33.9780000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (247, 4, N'WIN', N'CREDIT', 30, N'ROUND', 466, N'QC_WIN_466', CAST(N'2026-03-14T12:17:33.9840000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (248, 4, N'BET', N'DEBIT', 100, N'BET', 467, N'QC_BET_467', CAST(N'2026-03-14T12:17:35.4110000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (249, 4, N'WIN', N'CREDIT', 40, N'ROUND', 467, N'QC_WIN_467', CAST(N'2026-03-14T12:17:35.4130000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (250, 4, N'BET', N'DEBIT', 100, N'BET', 468, N'QC_BET_468', CAST(N'2026-03-14T12:17:36.8410000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (251, 4, N'WIN', N'CREDIT', 60, N'ROUND', 468, N'QC_WIN_468', CAST(N'2026-03-14T12:17:36.8550000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (252, 4, N'BET', N'DEBIT', 100, N'BET', 469, N'QC_BET_469', CAST(N'2026-03-14T12:17:38.8680000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (253, 4, N'WIN', N'CREDIT', 220, N'ROUND', 469, N'QC_WIN_469', CAST(N'2026-03-14T12:17:38.8810000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (254, 4, N'BET', N'DEBIT', 100, N'BET', 470, N'QC_BET_470', CAST(N'2026-03-14T12:17:40.2960000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (255, 4, N'WIN', N'CREDIT', 80, N'ROUND', 470, N'QC_WIN_470', CAST(N'2026-03-14T12:17:40.3050000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (256, 4, N'BET', N'DEBIT', 100, N'BET', 471, N'QC_BET_471', CAST(N'2026-03-14T12:17:41.7440000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (257, 4, N'BET', N'DEBIT', 100, N'BET', 472, N'QC_BET_472', CAST(N'2026-03-14T12:17:42.5600000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (258, 4, N'BET', N'DEBIT', 100, N'BET', 473, N'QC_BET_473', CAST(N'2026-03-14T12:17:43.3780000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (259, 4, N'WIN', N'CREDIT', 40, N'ROUND', 473, N'QC_WIN_473', CAST(N'2026-03-14T12:17:43.3830000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (260, 4, N'BET', N'DEBIT', 100, N'BET', 474, N'QC_BET_474', CAST(N'2026-03-14T12:17:44.7800000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (261, 4, N'WIN', N'CREDIT', 60, N'ROUND', 474, N'QC_WIN_474', CAST(N'2026-03-14T12:17:44.7840000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (262, 4, N'BET', N'DEBIT', 100, N'BET', 475, N'QC_BET_475', CAST(N'2026-03-14T12:17:46.1800000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (263, 4, N'BET', N'DEBIT', 100, N'BET', 476, N'QC_BET_476', CAST(N'2026-03-14T12:17:46.9930000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (264, 4, N'BET', N'DEBIT', 100, N'BET', 477, N'QC_BET_477', CAST(N'2026-03-14T12:17:47.8000000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (265, 4, N'WIN', N'CREDIT', 160, N'ROUND', 477, N'QC_WIN_477', CAST(N'2026-03-14T12:17:47.8040000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (266, 4, N'BET', N'DEBIT', 100, N'BET', 478, N'QC_BET_478', CAST(N'2026-03-14T12:17:49.7900000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (267, 4, N'WIN', N'CREDIT', 290, N'ROUND', 478, N'QC_WIN_478', CAST(N'2026-03-14T12:17:49.7940000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (268, 4, N'BET', N'DEBIT', 100, N'BET', 479, N'QC_BET_479', CAST(N'2026-03-14T12:17:51.1830000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (269, 4, N'WIN', N'CREDIT', 90, N'ROUND', 479, N'QC_WIN_479', CAST(N'2026-03-14T12:17:51.1870000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (270, 4, N'BET', N'DEBIT', 100, N'BET', 480, N'QC_BET_480', CAST(N'2026-03-14T12:17:52.5820000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (271, 4, N'BET', N'DEBIT', 100, N'BET', 481, N'QC_BET_481', CAST(N'2026-03-14T12:17:53.3870000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (272, 4, N'WIN', N'CREDIT', 340, N'ROUND', 481, N'QC_WIN_481', CAST(N'2026-03-14T12:17:53.3910000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (273, 4, N'BET', N'DEBIT', 100, N'BET', 482, N'QC_BET_482', CAST(N'2026-03-14T12:17:54.7850000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (274, 4, N'BET', N'DEBIT', 100, N'BET', 483, N'QC_BET_483', CAST(N'2026-03-14T12:17:55.5990000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (275, 4, N'WIN', N'CREDIT', 1210, N'ROUND', 483, N'QC_WIN_483', CAST(N'2026-03-14T12:17:55.6030000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (276, 4, N'BET', N'DEBIT', 100, N'BET', 484, N'QC_BET_484', CAST(N'2026-03-14T12:17:58.1890000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (277, 4, N'BET', N'DEBIT', 100, N'BET', 485, N'QC_BET_485', CAST(N'2026-03-14T12:17:59.0060000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (278, 4, N'BET', N'DEBIT', 100, N'BET', 486, N'QC_BET_486', CAST(N'2026-03-14T12:17:59.8030000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (279, 4, N'WIN', N'CREDIT', 720, N'ROUND', 486, N'QC_WIN_486', CAST(N'2026-03-14T12:17:59.8060000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (280, 4, N'BET', N'DEBIT', 100, N'BET', 487, N'QC_BET_487', CAST(N'2026-03-14T12:18:01.8270000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (281, 4, N'BET', N'DEBIT', 100, N'BET', 488, N'QC_BET_488', CAST(N'2026-03-14T12:18:02.6490000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (282, 4, N'BET', N'DEBIT', 100, N'BET', 489, N'QC_BET_489', CAST(N'2026-03-14T12:18:03.4640000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (283, 4, N'WIN', N'CREDIT', 320, N'ROUND', 489, N'QC_WIN_489', CAST(N'2026-03-14T12:18:03.4670000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (284, 4, N'BET', N'DEBIT', 100, N'BET', 490, N'QC_BET_490', CAST(N'2026-03-14T12:18:05.4500000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (285, 4, N'BET', N'DEBIT', 100, N'BET', 491, N'QC_BET_491', CAST(N'2026-03-14T12:18:06.2670000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (286, 4, N'WIN', N'CREDIT', 40, N'ROUND', 491, N'QC_WIN_491', CAST(N'2026-03-14T12:18:06.2700000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (287, 4, N'BET', N'DEBIT', 100, N'BET', 492, N'QC_BET_492', CAST(N'2026-03-14T12:18:07.6640000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (288, 4, N'WIN', N'CREDIT', 60, N'ROUND', 492, N'QC_WIN_492', CAST(N'2026-03-14T12:18:07.6680000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (289, 4, N'BET', N'DEBIT', 100, N'BET', 493, N'QC_BET_493', CAST(N'2026-03-14T12:18:09.0680000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (290, 4, N'BET', N'DEBIT', 100, N'BET', 494, N'QC_BET_494', CAST(N'2026-03-14T12:18:09.8730000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (291, 4, N'WIN', N'CREDIT', 260, N'ROUND', 494, N'QC_WIN_494', CAST(N'2026-03-14T12:18:09.8770000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (292, 4, N'BET', N'DEBIT', 100, N'BET', 495, N'QC_BET_495', CAST(N'2026-03-14T12:18:11.8740000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (293, 4, N'WIN', N'CREDIT', 1060, N'ROUND', 495, N'QC_WIN_495', CAST(N'2026-03-14T12:18:11.8770000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (294, 4, N'BET', N'DEBIT', 100, N'BET', 496, N'QC_BET_496', CAST(N'2026-03-14T12:18:13.2620000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (295, 4, N'WIN', N'CREDIT', 900, N'ROUND', 496, N'QC_WIN_496', CAST(N'2026-03-14T12:18:13.2650000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (296, 4, N'BET', N'DEBIT', 100, N'BET', 497, N'QC_BET_497', CAST(N'2026-03-14T12:18:14.6740000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (297, 4, N'BET', N'DEBIT', 100, N'BET', 498, N'QC_BET_498', CAST(N'2026-03-14T12:18:15.4780000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (298, 4, N'BET', N'DEBIT', 100, N'BET', 499, N'QC_BET_499', CAST(N'2026-03-14T12:18:16.3040000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (299, 4, N'BET', N'DEBIT', 100, N'BET', 500, N'QC_BET_500', CAST(N'2026-03-14T12:18:17.1160000' AS DateTime2))
GO
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (300, 4, N'WIN', N'CREDIT', 40, N'ROUND', 500, N'QC_WIN_500', CAST(N'2026-03-14T12:18:17.1210000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (301, 4, N'BET', N'DEBIT', 100, N'BET', 501, N'QC_BET_501', CAST(N'2026-03-14T12:18:18.5220000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (302, 4, N'BET', N'DEBIT', 100, N'BET', 502, N'QC_BET_502', CAST(N'2026-03-14T12:18:19.3590000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (303, 4, N'BET', N'DEBIT', 100, N'BET', 503, N'QC_BET_503', CAST(N'2026-03-14T12:18:20.1660000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (304, 4, N'WIN', N'CREDIT', 40, N'ROUND', 503, N'QC_WIN_503', CAST(N'2026-03-14T12:18:20.1700000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (305, 4, N'BET', N'DEBIT', 100, N'BET', 504, N'QC_BET_504', CAST(N'2026-03-14T12:18:21.5730000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (306, 4, N'BET', N'DEBIT', 100, N'BET', 505, N'QC_BET_505', CAST(N'2026-03-14T12:18:22.3790000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (307, 4, N'WIN', N'CREDIT', 230, N'ROUND', 505, N'QC_WIN_505', CAST(N'2026-03-14T12:18:22.3820000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (308, 4, N'BET', N'DEBIT', 100, N'BET', 506, N'QC_BET_506', CAST(N'2026-03-14T12:18:24.3800000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (309, 4, N'WIN', N'CREDIT', 580, N'ROUND', 506, N'QC_WIN_506', CAST(N'2026-03-14T12:18:24.3830000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (310, 4, N'BET', N'DEBIT', 100, N'BET', 507, N'QC_BET_507', CAST(N'2026-03-14T12:18:27.5540000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (311, 4, N'BET', N'DEBIT', 100, N'BET', 508, N'QC_BET_508', CAST(N'2026-03-14T12:18:28.3650000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (312, 4, N'WIN', N'CREDIT', 310, N'ROUND', 508, N'QC_WIN_508', CAST(N'2026-03-14T12:18:28.3680000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (313, 4, N'BET', N'DEBIT', 100, N'BET', 509, N'QC_BET_509', CAST(N'2026-03-14T12:18:30.3530000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (314, 4, N'WIN', N'CREDIT', 620, N'ROUND', 509, N'QC_WIN_509', CAST(N'2026-03-14T12:18:30.3550000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (315, 4, N'BET', N'DEBIT', 100, N'BET', 510, N'QC_BET_510', CAST(N'2026-03-14T12:18:32.3450000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (316, 4, N'BET', N'DEBIT', 100, N'BET', 511, N'QC_BET_511', CAST(N'2026-03-14T12:18:33.1580000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (317, 4, N'BET', N'DEBIT', 100, N'BET', 512, N'QC_BET_512', CAST(N'2026-03-14T12:18:33.9700000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (318, 4, N'WIN', N'CREDIT', 210, N'ROUND', 512, N'QC_WIN_512', CAST(N'2026-03-14T12:18:33.9720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (319, 4, N'BET', N'DEBIT', 100, N'BET', 513, N'QC_BET_513', CAST(N'2026-03-14T12:18:35.3690000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (320, 4, N'WIN', N'CREDIT', 1920, N'ROUND', 513, N'QC_WIN_513', CAST(N'2026-03-14T12:18:35.3720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (321, 4, N'BET', N'DEBIT', 100, N'BET', 514, N'QC_BET_514', CAST(N'2026-03-14T12:18:36.7900000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (322, 4, N'WIN', N'CREDIT', 230, N'ROUND', 514, N'QC_WIN_514', CAST(N'2026-03-14T12:18:36.7930000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (323, 4, N'BET', N'DEBIT', 100, N'BET', 515, N'QC_BET_515', CAST(N'2026-03-14T12:18:38.7820000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (324, 4, N'WIN', N'CREDIT', 420, N'ROUND', 515, N'QC_WIN_515', CAST(N'2026-03-14T12:18:38.7850000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (325, 4, N'BET', N'DEBIT', 100, N'BET', 516, N'QC_BET_516', CAST(N'2026-03-14T12:18:40.1930000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (326, 4, N'WIN', N'CREDIT', 500, N'ROUND', 516, N'QC_WIN_516', CAST(N'2026-03-14T12:18:40.1990000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (327, 4, N'BET', N'DEBIT', 100, N'BET', 517, N'QC_BET_517', CAST(N'2026-03-14T12:18:42.2780000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (328, 4, N'WIN', N'CREDIT', 700, N'ROUND', 517, N'QC_WIN_517', CAST(N'2026-03-14T12:18:42.2910000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (329, 4, N'BET', N'DEBIT', 100, N'BET', 518, N'QC_BET_518', CAST(N'2026-03-14T12:18:45.4740000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (330, 4, N'WIN', N'CREDIT', 2900, N'ROUND', 518, N'QC_WIN_518', CAST(N'2026-03-14T12:18:45.4910000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (331, 4, N'BET', N'DEBIT', 100, N'BET', 519, N'QC_BET_519', CAST(N'2026-03-14T12:18:48.6820000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (332, 4, N'WIN', N'CREDIT', 60, N'ROUND', 519, N'QC_WIN_519', CAST(N'2026-03-14T12:18:48.6950000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (333, 4, N'BET', N'DEBIT', 100, N'BET', 520, N'QC_BET_520', CAST(N'2026-03-14T12:18:50.1230000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (334, 4, N'WIN', N'CREDIT', 780, N'ROUND', 520, N'QC_WIN_520', CAST(N'2026-03-14T12:18:50.1280000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (335, 4, N'BET', N'DEBIT', 100, N'BET', 521, N'QC_BET_521', CAST(N'2026-03-14T12:18:51.5380000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (336, 4, N'BET', N'DEBIT', 100, N'BET', 522, N'QC_BET_522', CAST(N'2026-03-14T12:18:52.3480000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (337, 4, N'WIN', N'CREDIT', 1680, N'ROUND', 522, N'QC_WIN_522', CAST(N'2026-03-14T12:18:52.3530000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (338, 4, N'BET', N'DEBIT', 100, N'BET', 523, N'QC_BET_523', CAST(N'2026-03-14T12:18:55.5540000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (339, 4, N'BET', N'DEBIT', 100, N'BET', 524, N'QC_BET_524', CAST(N'2026-03-14T12:18:56.3720000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (340, 4, N'WIN', N'CREDIT', 140, N'ROUND', 524, N'QC_WIN_524', CAST(N'2026-03-14T12:18:56.3740000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (341, 4, N'BET', N'DEBIT', 100, N'BET', 525, N'QC_BET_525', CAST(N'2026-03-14T12:18:57.7780000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (342, 4, N'WIN', N'CREDIT', 2040, N'ROUND', 525, N'QC_WIN_525', CAST(N'2026-03-14T12:18:57.7830000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (343, 4, N'BET', N'DEBIT', 100, N'BET', 526, N'QC_BET_526', CAST(N'2026-03-14T12:18:59.1760000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (344, 4, N'BET', N'DEBIT', 100, N'BET', 527, N'QC_BET_527', CAST(N'2026-03-14T12:18:59.9910000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (345, 4, N'WIN', N'CREDIT', 100, N'ROUND', 527, N'QC_WIN_527', CAST(N'2026-03-14T12:18:59.9970000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (346, 4, N'BET', N'DEBIT', 100, N'BET', 528, N'QC_BET_528', CAST(N'2026-03-14T12:19:01.3960000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (347, 4, N'WIN', N'CREDIT', 90, N'ROUND', 528, N'QC_WIN_528', CAST(N'2026-03-14T12:19:01.3990000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (348, 4, N'BET', N'DEBIT', 100, N'BET', 529, N'QC_BET_529', CAST(N'2026-03-14T12:19:02.8030000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (349, 4, N'WIN', N'CREDIT', 20, N'ROUND', 529, N'QC_WIN_529', CAST(N'2026-03-14T12:19:02.8050000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (350, 4, N'BET', N'DEBIT', 100, N'BET', 530, N'QC_BET_530', CAST(N'2026-03-14T12:19:04.2050000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (351, 4, N'BET', N'DEBIT', 100, N'BET', 531, N'QC_BET_531', CAST(N'2026-03-14T12:19:05.0130000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (352, 4, N'WIN', N'CREDIT', 40, N'ROUND', 531, N'QC_WIN_531', CAST(N'2026-03-14T12:19:05.0150000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (353, 4, N'BET', N'DEBIT', 100, N'BET', 532, N'QC_BET_532', CAST(N'2026-03-14T12:19:06.9910000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (354, 4, N'BET', N'DEBIT', 100, N'BET', 533, N'QC_BET_533', CAST(N'2026-03-14T12:19:07.7970000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (355, 4, N'WIN', N'CREDIT', 340, N'ROUND', 533, N'QC_WIN_533', CAST(N'2026-03-14T12:19:07.7990000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (356, 4, N'BET', N'DEBIT', 100, N'BET', 534, N'QC_BET_534', CAST(N'2026-03-14T12:19:10.3650000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (357, 4, N'BET', N'DEBIT', 100, N'BET', 535, N'QC_BET_535', CAST(N'2026-03-14T12:19:11.1940000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (358, 4, N'WIN', N'CREDIT', 430, N'ROUND', 535, N'QC_WIN_535', CAST(N'2026-03-14T12:19:11.1970000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (359, 4, N'BET', N'DEBIT', 100, N'BET', 536, N'QC_BET_536', CAST(N'2026-03-14T12:19:13.1970000' AS DateTime2))
INSERT [wallet].[wallet_ledger_entries] ([id], [wallet_id], [type], [direction], [amount], [ref_type], [ref_id], [idempotency_key], [created_at]) VALUES (360, 4, N'BET', N'DEBIT', 100, N'BET', 537, N'QC_BET_537', CAST(N'2026-03-14T12:19:14.0050000' AS DateTime2))
SET IDENTITY_INSERT [wallet].[wallet_ledger_entries] OFF
GO
SET IDENTITY_INSERT [wallet].[wallets] ON 

INSERT [wallet].[wallets] ([id], [user_id], [currency_code], [available_balance], [held_balance], [lifetime_earned], [updated_at]) VALUES (1, 1, N'CHIP', 67890419, 0, 68112738, CAST(N'2026-03-13T04:59:19.0620000' AS DateTime2))
INSERT [wallet].[wallets] ([id], [user_id], [currency_code], [available_balance], [held_balance], [lifetime_earned], [updated_at]) VALUES (2, 2, N'CHIP', 15929, 0, 16331, CAST(N'2026-03-14T12:15:12.4190000' AS DateTime2))
INSERT [wallet].[wallets] ([id], [user_id], [currency_code], [available_balance], [held_balance], [lifetime_earned], [updated_at]) VALUES (3, 3, N'CHIP', 10000, 0, 10000, CAST(N'2026-03-14T12:13:27.0060000' AS DateTime2))
INSERT [wallet].[wallets] ([id], [user_id], [currency_code], [available_balance], [held_balance], [lifetime_earned], [updated_at]) VALUES (4, 4, N'CHIP', 28290, 0, 40190, CAST(N'2026-03-14T12:19:14.0050000' AS DateTime2))
SET IDENTITY_INSERT [wallet].[wallets] OFF
GO
/****** Object:  Index [IX_admin_actions_admin_time]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_admin_actions_admin_time] ON [admin].[admin_actions]
(
	[admin_user_id] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_audit_logs_actor]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_audit_logs_actor] ON [admin].[audit_logs]
(
	[actor_user_id] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_audit_logs_time]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_audit_logs_time] ON [admin].[audit_logs]
(
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_otp_requests_expires]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_otp_requests_expires] ON [core].[otp_requests]
(
	[expires_at] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_otp_requests_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_otp_requests_user] ON [core].[otp_requests]
(
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_refresh_tokens_expires]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_refresh_tokens_expires] ON [core].[refresh_tokens]
(
	[expires_at] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_refresh_tokens_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_refresh_tokens_user] ON [core].[refresh_tokens]
(
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_refresh_tokens_token_hash]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_refresh_tokens_token_hash] ON [core].[refresh_tokens]
(
	[token_hash] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_roles_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_roles_code] ON [core].[roles]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_security_events_time]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_security_events_time] ON [core].[security_events]
(
	[created_at] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_security_events_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_security_events_user] ON [core].[security_events]
(
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_user_devices_last_seen]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_user_devices_last_seen] ON [core].[user_devices]
(
	[last_seen_at] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_user_devices_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_user_devices_user] ON [core].[user_devices]
(
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [UQ_users_public_id]    Script Date: 3/18/2026 12:57:37 AM ******/
ALTER TABLE [core].[users] ADD  CONSTRAINT [UQ_users_public_id] UNIQUE NONCLUSTERED 
(
	[public_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_users_email]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_users_email] ON [core].[users]
(
	[email] ASC
)
WHERE ([email] IS NOT NULL)
WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_users_phone]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_users_phone] ON [core].[users]
(
	[phone] ASC
)
WHERE ([phone] IS NOT NULL)
WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_users_username]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_users_username] ON [core].[users]
(
	[username] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_game_assets_game]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_game_assets_game] ON [game].[game_assets]
(
	[game_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_game_categories_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_game_categories_code] ON [game].[game_categories]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_game_providers_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_game_providers_code] ON [game].[game_providers]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_game_rooms_game]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_game_rooms_game] ON [game].[game_rooms]
(
	[game_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_game_rooms_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_game_rooms_code] ON [game].[game_rooms]
(
	[game_id] ASC,
	[room_code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_game_rule_bindings_game]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_game_rule_bindings_game] ON [game].[game_rule_bindings]
(
	[game_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_game_rule_sets_game]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_game_rule_sets_game] ON [game].[game_rule_sets]
(
	[game_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [UX_game_rule_sets_game_version]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_game_rule_sets_game_version] ON [game].[game_rule_sets]
(
	[game_id] ASC,
	[version] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_game_tags_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_game_tags_code] ON [game].[game_tags]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_game_types_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_game_types_code] ON [game].[game_types]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_games_cat]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_games_cat] ON [game].[games]
(
	[category_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_games_provider]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_games_provider] ON [game].[games]
(
	[provider_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_games_type]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_games_type] ON [game].[games]
(
	[game_type_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_games_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_games_code] ON [game].[games]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [UX_jackpot_pools_game]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_jackpot_pools_game] ON [game].[jackpot_pools]
(
	[game_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_leaderboard_entries_rank]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_leaderboard_entries_rank] ON [game].[leaderboard_entries]
(
	[leaderboard_id] ASC,
	[rank] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [IX_leaderboards_game_scope]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_leaderboards_game_scope] ON [game].[leaderboards]
(
	[game_id] ASC,
	[scope] ASC,
	[period_start] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_odds_profiles_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_odds_profiles_code] ON [game].[odds_profiles]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_room_members_room]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_room_members_room] ON [game].[room_members]
(
	[room_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_room_members_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_room_members_user] ON [game].[room_members]
(
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_user_favorites_game]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_user_favorites_game] ON [game].[user_favorites]
(
	[game_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_deposit_events_order_time]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_deposit_events_order_time] ON [payment].[deposit_events]
(
	[deposit_order_id] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_deposit_orders_selected_promotion]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_deposit_orders_selected_promotion] ON [payment].[deposit_orders]
(
	[selected_promotion_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_deposit_orders_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_deposit_orders_user] ON [payment].[deposit_orders]
(
	[user_id] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_deposit_orders_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_deposit_orders_code] ON [payment].[deposit_orders]
(
	[order_code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_deposit_packages_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_deposit_packages_code] ON [payment].[deposit_packages]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [IX_payment_gateway_configs_gateway_mode]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_payment_gateway_configs_gateway_mode] ON [payment].[payment_gateway_configs]
(
	[gateway] ASC,
	[mode] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_payout_events_job_time]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_payout_events_job_time] ON [payment].[payout_events]
(
	[payout_job_id] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [UX_payout_jobs_withdraw]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_payout_jobs_withdraw] ON [payment].[payout_jobs]
(
	[withdraw_request_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_withdraw_channels_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_withdraw_channels_code] ON [payment].[withdraw_channels]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [IX_withdraw_requests_status]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_withdraw_requests_status] ON [payment].[withdraw_requests]
(
	[status] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_withdraw_requests_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_withdraw_requests_user] ON [payment].[withdraw_requests]
(
	[user_id] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [UX_mission_progress_unique]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_mission_progress_unique] ON [promo].[mission_progress]
(
	[mission_id] ASC,
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_missions_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_missions_code] ON [promo].[missions]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_promotion_claims_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_promotion_claims_user] ON [promo].[promotion_claims]
(
	[user_id] ASC,
	[claim_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_promotion_rules_promo]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_promotion_rules_promo] ON [promo].[promotion_rules]
(
	[promotion_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_promotions_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_promotions_code] ON [promo].[promotions]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_vip_tiers_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_vip_tiers_code] ON [promo].[vip_tiers]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [UX_risk_cases_event]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_risk_cases_event] ON [risk].[risk_cases]
(
	[risk_event_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_risk_events_user_time]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_risk_events_user_time] ON [risk].[risk_events]
(
	[user_id] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_risk_rules_code]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_risk_rules_code] ON [risk].[risk_rules]
(
	[code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_device_tokens_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_device_tokens_user] ON [support].[device_tokens]
(
	[user_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_device_tokens_token]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_device_tokens_token] ON [support].[device_tokens]
(
	[token] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [IX_faqs_cat_order]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_faqs_cat_order] ON [support].[faqs]
(
	[category] ASC,
	[display_order] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_support_tickets_user]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_support_tickets_user] ON [support].[support_tickets]
(
	[user_id] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_ticket_attachments_ticket]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_ticket_attachments_ticket] ON [support].[ticket_attachments]
(
	[ticket_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_ticket_messages_ticket_time]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_ticket_messages_ticket_time] ON [support].[ticket_messages]
(
	[ticket_id] ASC,
	[created_at] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [UX_balance_snapshots_day]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_balance_snapshots_day] ON [wallet].[balance_snapshots]
(
	[wallet_id] ASC,
	[as_of_date] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [IX_wallet_holds_ref]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_wallet_holds_ref] ON [wallet].[wallet_holds]
(
	[ref_type] ASC,
	[ref_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [IX_wallet_holds_wallet_status]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_wallet_holds_wallet_status] ON [wallet].[wallet_holds]
(
	[wallet_id] ASC,
	[status] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [IX_wallet_ledger_ref]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_wallet_ledger_ref] ON [wallet].[wallet_ledger_entries]
(
	[ref_type] ASC,
	[ref_id] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_wallet_ledger_wallet_time]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE NONCLUSTERED INDEX [IX_wallet_ledger_wallet_time] ON [wallet].[wallet_ledger_entries]
(
	[wallet_id] ASC,
	[created_at] DESC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_wallet_ledger_idem]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_wallet_ledger_idem] ON [wallet].[wallet_ledger_entries]
(
	[idempotency_key] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_wallets_user_currency]    Script Date: 3/18/2026 12:57:37 AM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_wallets_user_currency] ON [wallet].[wallets]
(
	[user_id] ASC,
	[currency_code] ASC
)WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
ALTER TABLE [admin].[admin_actions] ADD  CONSTRAINT [DF_admin_actions_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [admin].[audit_logs] ADD  CONSTRAINT [DF_audit_logs_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [core].[otp_requests] ADD  DEFAULT (newsequentialid()) FOR [id]
GO
ALTER TABLE [core].[otp_requests] ADD  CONSTRAINT [DF_otp_requests_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [core].[refresh_tokens] ADD  DEFAULT (newsequentialid()) FOR [id]
GO
ALTER TABLE [core].[refresh_tokens] ADD  CONSTRAINT [DF_refresh_tokens_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [core].[security_events] ADD  CONSTRAINT [DF_security_events_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [core].[user_credentials] ADD  CONSTRAINT [DF_user_credentials_pwd_changed]  DEFAULT (sysutcdatetime()) FOR [password_changed_at]
GO
ALTER TABLE [core].[user_devices] ADD  DEFAULT (newsequentialid()) FOR [id]
GO
ALTER TABLE [core].[user_devices] ADD  CONSTRAINT [DF_user_devices_last_seen]  DEFAULT (sysutcdatetime()) FOR [last_seen_at]
GO
ALTER TABLE [core].[user_devices] ADD  CONSTRAINT [DF_user_devices_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [core].[users] ADD  CONSTRAINT [DF_users_public_id]  DEFAULT (newsequentialid()) FOR [public_id]
GO
ALTER TABLE [core].[users] ADD  CONSTRAINT [DF_users_status]  DEFAULT (N'ACTIVE') FOR [status]
GO
ALTER TABLE [core].[users] ADD  CONSTRAINT [DF_users_created_at]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [game].[game_assets] ADD  CONSTRAINT [DF_game_assets_sort]  DEFAULT ((0)) FOR [sort_order]
GO
ALTER TABLE [game].[game_categories] ADD  CONSTRAINT [DF_game_categories_order]  DEFAULT ((0)) FOR [display_order]
GO
ALTER TABLE [game].[game_categories] ADD  CONSTRAINT [DF_game_categories_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [game].[game_providers] ADD  CONSTRAINT [DF_game_providers_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [game].[game_rooms] ADD  CONSTRAINT [DF_game_rooms_status]  DEFAULT (N'ACTIVE') FOR [status]
GO
ALTER TABLE [game].[game_rooms] ADD  CONSTRAINT [DF_game_rooms_mode]  DEFAULT (N'CHIP') FOR [mode]
GO
ALTER TABLE [game].[game_rooms] ADD  CONSTRAINT [DF_game_rooms_minbet]  DEFAULT ((10)) FOR [min_bet]
GO
ALTER TABLE [game].[game_rooms] ADD  CONSTRAINT [DF_game_rooms_maxbet]  DEFAULT ((10000)) FOR [max_bet]
GO
ALTER TABLE [game].[game_rooms] ADD  CONSTRAINT [DF_game_rooms_maxplayers]  DEFAULT ((50)) FOR [max_players]
GO
ALTER TABLE [game].[game_rooms] ADD  CONSTRAINT [DF_game_rooms_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [game].[game_rule_bindings] ADD  CONSTRAINT [DF_game_rule_bindings_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [game].[game_rule_sets] ADD  CONSTRAINT [DF_game_rule_sets_active]  DEFAULT ((0)) FOR [is_active]
GO
ALTER TABLE [game].[game_rule_sets] ADD  CONSTRAINT [DF_game_rule_sets_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [game].[game_tags] ADD  CONSTRAINT [DF_game_tags_active]  DEFAULT ((1)) FOR [active]
GO
ALTER TABLE [game].[game_types] ADD  CONSTRAINT [DF_game_types_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [game].[games] ADD  CONSTRAINT [DF_games_status]  DEFAULT (N'ACTIVE') FOR [status]
GO
ALTER TABLE [game].[games] ADD  CONSTRAINT [DF_games_minbet]  DEFAULT ((10)) FOR [min_bet]
GO
ALTER TABLE [game].[games] ADD  CONSTRAINT [DF_games_maxbet]  DEFAULT ((10000)) FOR [max_bet]
GO
ALTER TABLE [game].[games] ADD  CONSTRAINT [DF_games_has_demo]  DEFAULT ((1)) FOR [has_demo]
GO
ALTER TABLE [game].[games] ADD  CONSTRAINT [DF_games_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [game].[jackpot_pools] ADD  CONSTRAINT [DF_jackpot_pool_balance]  DEFAULT ((0)) FOR [pool_balance]
GO
ALTER TABLE [game].[jackpot_pools] ADD  CONSTRAINT [DF_jackpot_contrib]  DEFAULT ((0.010000)) FOR [contribution_rate]
GO
ALTER TABLE [game].[jackpot_pools] ADD  CONSTRAINT [DF_jackpot_updated]  DEFAULT (sysutcdatetime()) FOR [updated_at]
GO
ALTER TABLE [game].[odds_profiles] ADD  CONSTRAINT [DF_odds_profiles_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [game].[odds_profiles] ADD  CONSTRAINT [DF_odds_profiles_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [game].[room_members] ADD  CONSTRAINT [DF_room_members_joined]  DEFAULT (sysutcdatetime()) FOR [joined_at]
GO
ALTER TABLE [game].[room_members] ADD  CONSTRAINT [DF_room_members_last_seen]  DEFAULT (sysutcdatetime()) FOR [last_seen_at]
GO
ALTER TABLE [game].[user_favorites] ADD  CONSTRAINT [DF_user_favorites_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [game].[user_recent_games] ADD  CONSTRAINT [DF_user_recent_last]  DEFAULT (sysutcdatetime()) FOR [last_played_at]
GO
ALTER TABLE [payment].[deposit_events] ADD  CONSTRAINT [DF_deposit_events_sig]  DEFAULT ((0)) FOR [signature_ok]
GO
ALTER TABLE [payment].[deposit_events] ADD  CONSTRAINT [DF_deposit_events_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [payment].[deposit_orders] ADD  CONSTRAINT [DF_deposit_orders_status]  DEFAULT (N'PENDING') FOR [status]
GO
ALTER TABLE [payment].[deposit_orders] ADD  CONSTRAINT [DF_deposit_orders_gateway]  DEFAULT (N'VNPAY_SANDBOX') FOR [gateway]
GO
ALTER TABLE [payment].[deposit_orders] ADD  CONSTRAINT [DF_deposit_orders_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [payment].[deposit_packages] ADD  CONSTRAINT [DF_deposit_packages_bonus]  DEFAULT ((0)) FOR [bonus_chip]
GO
ALTER TABLE [payment].[deposit_packages] ADD  CONSTRAINT [DF_deposit_packages_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [payment].[deposit_packages] ADD  CONSTRAINT [DF_deposit_packages_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [payment].[payment_gateway_configs] ADD  CONSTRAINT [DF_payment_gateway_configs_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [payment].[payout_events] ADD  CONSTRAINT [DF_payout_events_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [payment].[payout_jobs] ADD  CONSTRAINT [DF_payout_jobs_provider]  DEFAULT (N'MOCK') FOR [provider]
GO
ALTER TABLE [payment].[payout_jobs] ADD  CONSTRAINT [DF_payout_jobs_status]  DEFAULT (N'CREATED') FOR [status]
GO
ALTER TABLE [payment].[withdraw_channels] ADD  CONSTRAINT [DF_withdraw_channels_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [payment].[withdraw_requests] ADD  CONSTRAINT [DF_withdraw_requests_status]  DEFAULT (N'PENDING_REVIEW') FOR [status]
GO
ALTER TABLE [payment].[withdraw_requests] ADD  CONSTRAINT [DF_withdraw_requests_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [promo].[mission_progress] ADD  CONSTRAINT [DF_mission_progress_status]  DEFAULT (N'IN_PROGRESS') FOR [status]
GO
ALTER TABLE [promo].[mission_progress] ADD  CONSTRAINT [DF_mission_progress_updated]  DEFAULT (sysutcdatetime()) FOR [updated_at]
GO
ALTER TABLE [promo].[missions] ADD  CONSTRAINT [DF_missions_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [promo].[promotion_claims] ADD  CONSTRAINT [DF_promotion_claims_claim]  DEFAULT (sysutcdatetime()) FOR [claim_at]
GO
ALTER TABLE [promo].[promotion_claims] ADD  CONSTRAINT [DF_promotion_claims_required_wager]  DEFAULT ((0)) FOR [required_wager]
GO
ALTER TABLE [promo].[promotion_claims] ADD  CONSTRAINT [DF_promotion_claims_current_wager]  DEFAULT ((0)) FOR [current_wager]
GO
ALTER TABLE [promo].[promotion_claims] ADD  CONSTRAINT [DF_promotion_claims_wagering_status]  DEFAULT (N'LOCKED') FOR [wagering_status]
GO
ALTER TABLE [promo].[promotion_rules] ADD  CONSTRAINT [DF_promotion_rules_max]  DEFAULT ((1)) FOR [max_claims_per_user]
GO
ALTER TABLE [promo].[promotions] ADD  CONSTRAINT [DF_promotions_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [promo].[user_vip] ADD  CONSTRAINT [DF_user_vip_points]  DEFAULT ((0)) FOR [vip_points]
GO
ALTER TABLE [promo].[user_vip] ADD  CONSTRAINT [DF_user_vip_updated]  DEFAULT (sysutcdatetime()) FOR [updated_at]
GO
ALTER TABLE [risk].[risk_cases] ADD  CONSTRAINT [DF_risk_cases_status]  DEFAULT (N'OPEN') FOR [status]
GO
ALTER TABLE [risk].[risk_events] ADD  CONSTRAINT [DF_risk_events_status]  DEFAULT (N'OPEN') FOR [status]
GO
ALTER TABLE [risk].[risk_events] ADD  CONSTRAINT [DF_risk_events_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [risk].[risk_rules] ADD  CONSTRAINT [DF_risk_rules_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [support].[device_tokens] ADD  CONSTRAINT [DF_device_tokens_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [support].[faqs] ADD  CONSTRAINT [DF_faqs_active]  DEFAULT ((1)) FOR [is_active]
GO
ALTER TABLE [support].[faqs] ADD  CONSTRAINT [DF_faqs_order]  DEFAULT ((0)) FOR [display_order]
GO
ALTER TABLE [support].[notification_receipts] ADD  CONSTRAINT [DF_notification_receipts_read]  DEFAULT ((0)) FOR [is_read]
GO
ALTER TABLE [support].[notifications] ADD  CONSTRAINT [DF_notifications_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [support].[support_tickets] ADD  CONSTRAINT [DF_support_tickets_status]  DEFAULT (N'OPEN') FOR [status]
GO
ALTER TABLE [support].[support_tickets] ADD  CONSTRAINT [DF_support_tickets_priority]  DEFAULT (N'LOW') FOR [priority]
GO
ALTER TABLE [support].[support_tickets] ADD  CONSTRAINT [DF_support_tickets_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [support].[ticket_attachments] ADD  CONSTRAINT [DF_ticket_attachments_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [support].[ticket_messages] ADD  CONSTRAINT [DF_ticket_messages_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [wallet].[balance_snapshots] ADD  CONSTRAINT [DF_balance_snapshots_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [wallet].[wallet_holds] ADD  CONSTRAINT [DF_wallet_holds_status]  DEFAULT (N'HELD') FOR [status]
GO
ALTER TABLE [wallet].[wallet_holds] ADD  CONSTRAINT [DF_wallet_holds_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [wallet].[wallet_ledger_entries] ADD  CONSTRAINT [DF_wallet_ledger_created]  DEFAULT (sysutcdatetime()) FOR [created_at]
GO
ALTER TABLE [wallet].[wallets] ADD  CONSTRAINT [DF_wallets_currency]  DEFAULT (N'CHIP') FOR [currency_code]
GO
ALTER TABLE [wallet].[wallets] ADD  CONSTRAINT [DF_wallets_available]  DEFAULT ((0)) FOR [available_balance]
GO
ALTER TABLE [wallet].[wallets] ADD  CONSTRAINT [DF_wallets_held]  DEFAULT ((0)) FOR [held_balance]
GO
ALTER TABLE [wallet].[wallets] ADD  CONSTRAINT [DF_wallets_lifetime]  DEFAULT ((0)) FOR [lifetime_earned]
GO
ALTER TABLE [wallet].[wallets] ADD  CONSTRAINT [DF_wallets_updated]  DEFAULT (sysutcdatetime()) FOR [updated_at]
GO
ALTER TABLE [admin].[admin_actions]  WITH CHECK ADD  CONSTRAINT [FK_admin_actions_admin] FOREIGN KEY([admin_user_id])
REFERENCES [core].[users] ([id])
GO
ALTER TABLE [admin].[admin_actions] CHECK CONSTRAINT [FK_admin_actions_admin]
GO
ALTER TABLE [admin].[audit_logs]  WITH CHECK ADD  CONSTRAINT [FK_audit_logs_actor] FOREIGN KEY([actor_user_id])
REFERENCES [core].[users] ([id])
GO
ALTER TABLE [admin].[audit_logs] CHECK CONSTRAINT [FK_audit_logs_actor]
GO
ALTER TABLE [core].[otp_requests]  WITH CHECK ADD  CONSTRAINT [FK_otp_requests_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE SET NULL
GO
ALTER TABLE [core].[otp_requests] CHECK CONSTRAINT [FK_otp_requests_user]
GO
ALTER TABLE [core].[refresh_tokens]  WITH CHECK ADD  CONSTRAINT [FK_refresh_tokens_device] FOREIGN KEY([device_id])
REFERENCES [core].[user_devices] ([id])
GO
ALTER TABLE [core].[refresh_tokens] CHECK CONSTRAINT [FK_refresh_tokens_device]
GO
ALTER TABLE [core].[refresh_tokens]  WITH CHECK ADD  CONSTRAINT [FK_refresh_tokens_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [core].[refresh_tokens] CHECK CONSTRAINT [FK_refresh_tokens_user]
GO
ALTER TABLE [core].[security_events]  WITH CHECK ADD  CONSTRAINT [FK_security_events_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE SET NULL
GO
ALTER TABLE [core].[security_events] CHECK CONSTRAINT [FK_security_events_user]
GO
ALTER TABLE [core].[user_credentials]  WITH CHECK ADD  CONSTRAINT [FK_user_credentials_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [core].[user_credentials] CHECK CONSTRAINT [FK_user_credentials_user]
GO
ALTER TABLE [core].[user_devices]  WITH CHECK ADD  CONSTRAINT [FK_user_devices_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [core].[user_devices] CHECK CONSTRAINT [FK_user_devices_user]
GO
ALTER TABLE [core].[user_roles]  WITH CHECK ADD  CONSTRAINT [FK_user_roles_role] FOREIGN KEY([role_id])
REFERENCES [core].[roles] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [core].[user_roles] CHECK CONSTRAINT [FK_user_roles_role]
GO
ALTER TABLE [core].[user_roles]  WITH CHECK ADD  CONSTRAINT [FK_user_roles_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [core].[user_roles] CHECK CONSTRAINT [FK_user_roles_user]
GO
ALTER TABLE [game].[game_assets]  WITH CHECK ADD  CONSTRAINT [FK_game_assets_game] FOREIGN KEY([game_id])
REFERENCES [game].[games] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[game_assets] CHECK CONSTRAINT [FK_game_assets_game]
GO
ALTER TABLE [game].[game_rooms]  WITH CHECK ADD  CONSTRAINT [FK_game_rooms_game] FOREIGN KEY([game_id])
REFERENCES [game].[games] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[game_rooms] CHECK CONSTRAINT [FK_game_rooms_game]
GO
ALTER TABLE [game].[game_rule_bindings]  WITH CHECK ADD  CONSTRAINT [FK_game_rule_bindings_game] FOREIGN KEY([game_id])
REFERENCES [game].[games] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[game_rule_bindings] CHECK CONSTRAINT [FK_game_rule_bindings_game]
GO
ALTER TABLE [game].[game_rule_bindings]  WITH CHECK ADD  CONSTRAINT [FK_game_rule_bindings_odds] FOREIGN KEY([odds_profile_id])
REFERENCES [game].[odds_profiles] ([id])
ON DELETE SET NULL
GO
ALTER TABLE [game].[game_rule_bindings] CHECK CONSTRAINT [FK_game_rule_bindings_odds]
GO
ALTER TABLE [game].[game_rule_bindings]  WITH CHECK ADD  CONSTRAINT [FK_game_rule_bindings_room] FOREIGN KEY([room_id])
REFERENCES [game].[game_rooms] ([id])
GO
ALTER TABLE [game].[game_rule_bindings] CHECK CONSTRAINT [FK_game_rule_bindings_room]
GO
ALTER TABLE [game].[game_rule_bindings]  WITH CHECK ADD  CONSTRAINT [FK_game_rule_bindings_ruleset] FOREIGN KEY([ruleset_id])
REFERENCES [game].[game_rule_sets] ([id])
GO
ALTER TABLE [game].[game_rule_bindings] CHECK CONSTRAINT [FK_game_rule_bindings_ruleset]
GO
ALTER TABLE [game].[game_rule_sets]  WITH CHECK ADD  CONSTRAINT [FK_game_rule_sets_game] FOREIGN KEY([game_id])
REFERENCES [game].[games] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[game_rule_sets] CHECK CONSTRAINT [FK_game_rule_sets_game]
GO
ALTER TABLE [game].[game_tag_map]  WITH CHECK ADD  CONSTRAINT [FK_game_tag_map_game] FOREIGN KEY([game_id])
REFERENCES [game].[games] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[game_tag_map] CHECK CONSTRAINT [FK_game_tag_map_game]
GO
ALTER TABLE [game].[game_tag_map]  WITH CHECK ADD  CONSTRAINT [FK_game_tag_map_tag] FOREIGN KEY([tag_id])
REFERENCES [game].[game_tags] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[game_tag_map] CHECK CONSTRAINT [FK_game_tag_map_tag]
GO
ALTER TABLE [game].[games]  WITH CHECK ADD  CONSTRAINT [FK_games_category] FOREIGN KEY([category_id])
REFERENCES [game].[game_categories] ([id])
GO
ALTER TABLE [game].[games] CHECK CONSTRAINT [FK_games_category]
GO
ALTER TABLE [game].[games]  WITH CHECK ADD  CONSTRAINT [FK_games_provider] FOREIGN KEY([provider_id])
REFERENCES [game].[game_providers] ([id])
GO
ALTER TABLE [game].[games] CHECK CONSTRAINT [FK_games_provider]
GO
ALTER TABLE [game].[games]  WITH CHECK ADD  CONSTRAINT [FK_games_type] FOREIGN KEY([game_type_id])
REFERENCES [game].[game_types] ([id])
GO
ALTER TABLE [game].[games] CHECK CONSTRAINT [FK_games_type]
GO
ALTER TABLE [game].[jackpot_pools]  WITH CHECK ADD  CONSTRAINT [FK_jackpot_pools_game] FOREIGN KEY([game_id])
REFERENCES [game].[games] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[jackpot_pools] CHECK CONSTRAINT [FK_jackpot_pools_game]
GO
ALTER TABLE [game].[leaderboard_entries]  WITH CHECK ADD  CONSTRAINT [FK_leaderboard_entries_lb] FOREIGN KEY([leaderboard_id])
REFERENCES [game].[leaderboards] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[leaderboard_entries] CHECK CONSTRAINT [FK_leaderboard_entries_lb]
GO
ALTER TABLE [game].[leaderboard_entries]  WITH CHECK ADD  CONSTRAINT [FK_leaderboard_entries_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[leaderboard_entries] CHECK CONSTRAINT [FK_leaderboard_entries_user]
GO
ALTER TABLE [game].[leaderboards]  WITH CHECK ADD  CONSTRAINT [FK_leaderboards_game] FOREIGN KEY([game_id])
REFERENCES [game].[games] ([id])
ON DELETE SET NULL
GO
ALTER TABLE [game].[leaderboards] CHECK CONSTRAINT [FK_leaderboards_game]
GO
ALTER TABLE [game].[room_members]  WITH CHECK ADD  CONSTRAINT [FK_room_members_room] FOREIGN KEY([room_id])
REFERENCES [game].[game_rooms] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[room_members] CHECK CONSTRAINT [FK_room_members_room]
GO
ALTER TABLE [game].[room_members]  WITH CHECK ADD  CONSTRAINT [FK_room_members_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[room_members] CHECK CONSTRAINT [FK_room_members_user]
GO
ALTER TABLE [game].[user_favorites]  WITH CHECK ADD  CONSTRAINT [FK_user_favorites_game] FOREIGN KEY([game_id])
REFERENCES [game].[games] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[user_favorites] CHECK CONSTRAINT [FK_user_favorites_game]
GO
ALTER TABLE [game].[user_favorites]  WITH CHECK ADD  CONSTRAINT [FK_user_favorites_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[user_favorites] CHECK CONSTRAINT [FK_user_favorites_user]
GO
ALTER TABLE [game].[user_recent_games]  WITH CHECK ADD  CONSTRAINT [FK_user_recent_game] FOREIGN KEY([game_id])
REFERENCES [game].[games] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[user_recent_games] CHECK CONSTRAINT [FK_user_recent_game]
GO
ALTER TABLE [game].[user_recent_games]  WITH CHECK ADD  CONSTRAINT [FK_user_recent_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [game].[user_recent_games] CHECK CONSTRAINT [FK_user_recent_user]
GO
ALTER TABLE [payment].[deposit_events]  WITH CHECK ADD  CONSTRAINT [FK_deposit_events_order] FOREIGN KEY([deposit_order_id])
REFERENCES [payment].[deposit_orders] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [payment].[deposit_events] CHECK CONSTRAINT [FK_deposit_events_order]
GO
ALTER TABLE [payment].[deposit_orders]  WITH CHECK ADD  CONSTRAINT [FK_deposit_orders_package] FOREIGN KEY([package_id])
REFERENCES [payment].[deposit_packages] ([id])
ON DELETE SET NULL
GO
ALTER TABLE [payment].[deposit_orders] CHECK CONSTRAINT [FK_deposit_orders_package]
GO
ALTER TABLE [payment].[deposit_orders]  WITH CHECK ADD  CONSTRAINT [FK_deposit_orders_selected_promotion] FOREIGN KEY([selected_promotion_id])
REFERENCES [promo].[promotions] ([id])
GO
ALTER TABLE [payment].[deposit_orders] CHECK CONSTRAINT [FK_deposit_orders_selected_promotion]
GO
ALTER TABLE [payment].[deposit_orders]  WITH CHECK ADD  CONSTRAINT [FK_deposit_orders_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [payment].[deposit_orders] CHECK CONSTRAINT [FK_deposit_orders_user]
GO
ALTER TABLE [payment].[payout_events]  WITH CHECK ADD  CONSTRAINT [FK_payout_events_job] FOREIGN KEY([payout_job_id])
REFERENCES [payment].[payout_jobs] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [payment].[payout_events] CHECK CONSTRAINT [FK_payout_events_job]
GO
ALTER TABLE [payment].[payout_jobs]  WITH CHECK ADD  CONSTRAINT [FK_payout_jobs_withdraw] FOREIGN KEY([withdraw_request_id])
REFERENCES [payment].[withdraw_requests] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [payment].[payout_jobs] CHECK CONSTRAINT [FK_payout_jobs_withdraw]
GO
ALTER TABLE [payment].[withdraw_requests]  WITH CHECK ADD  CONSTRAINT [FK_withdraw_requests_channel] FOREIGN KEY([channel_id])
REFERENCES [payment].[withdraw_channels] ([id])
GO
ALTER TABLE [payment].[withdraw_requests] CHECK CONSTRAINT [FK_withdraw_requests_channel]
GO
ALTER TABLE [payment].[withdraw_requests]  WITH CHECK ADD  CONSTRAINT [FK_withdraw_requests_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [payment].[withdraw_requests] CHECK CONSTRAINT [FK_withdraw_requests_user]
GO
ALTER TABLE [promo].[mission_progress]  WITH CHECK ADD  CONSTRAINT [FK_mission_progress_mission] FOREIGN KEY([mission_id])
REFERENCES [promo].[missions] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [promo].[mission_progress] CHECK CONSTRAINT [FK_mission_progress_mission]
GO
ALTER TABLE [promo].[mission_progress]  WITH CHECK ADD  CONSTRAINT [FK_mission_progress_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [promo].[mission_progress] CHECK CONSTRAINT [FK_mission_progress_user]
GO
ALTER TABLE [promo].[promotion_claims]  WITH CHECK ADD  CONSTRAINT [FK_promotion_claims_promo] FOREIGN KEY([promotion_id])
REFERENCES [promo].[promotions] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [promo].[promotion_claims] CHECK CONSTRAINT [FK_promotion_claims_promo]
GO
ALTER TABLE [promo].[promotion_claims]  WITH CHECK ADD  CONSTRAINT [FK_promotion_claims_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [promo].[promotion_claims] CHECK CONSTRAINT [FK_promotion_claims_user]
GO
ALTER TABLE [promo].[promotion_rules]  WITH CHECK ADD  CONSTRAINT [FK_promotion_rules_promo] FOREIGN KEY([promotion_id])
REFERENCES [promo].[promotions] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [promo].[promotion_rules] CHECK CONSTRAINT [FK_promotion_rules_promo]
GO
ALTER TABLE [promo].[user_vip]  WITH CHECK ADD  CONSTRAINT [FK_user_vip_tier] FOREIGN KEY([vip_tier_id])
REFERENCES [promo].[vip_tiers] ([id])
GO
ALTER TABLE [promo].[user_vip] CHECK CONSTRAINT [FK_user_vip_tier]
GO
ALTER TABLE [promo].[user_vip]  WITH CHECK ADD  CONSTRAINT [FK_user_vip_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [promo].[user_vip] CHECK CONSTRAINT [FK_user_vip_user]
GO
ALTER TABLE [risk].[risk_cases]  WITH CHECK ADD  CONSTRAINT [FK_risk_cases_admin] FOREIGN KEY([assigned_admin_id])
REFERENCES [core].[users] ([id])
GO
ALTER TABLE [risk].[risk_cases] CHECK CONSTRAINT [FK_risk_cases_admin]
GO
ALTER TABLE [risk].[risk_cases]  WITH CHECK ADD  CONSTRAINT [FK_risk_cases_event] FOREIGN KEY([risk_event_id])
REFERENCES [risk].[risk_events] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [risk].[risk_cases] CHECK CONSTRAINT [FK_risk_cases_event]
GO
ALTER TABLE [risk].[risk_events]  WITH CHECK ADD  CONSTRAINT [FK_risk_events_rule] FOREIGN KEY([rule_id])
REFERENCES [risk].[risk_rules] ([id])
GO
ALTER TABLE [risk].[risk_events] CHECK CONSTRAINT [FK_risk_events_rule]
GO
ALTER TABLE [risk].[risk_events]  WITH CHECK ADD  CONSTRAINT [FK_risk_events_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [risk].[risk_events] CHECK CONSTRAINT [FK_risk_events_user]
GO
ALTER TABLE [support].[device_tokens]  WITH CHECK ADD  CONSTRAINT [FK_device_tokens_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [support].[device_tokens] CHECK CONSTRAINT [FK_device_tokens_user]
GO
ALTER TABLE [support].[notification_receipts]  WITH CHECK ADD  CONSTRAINT [FK_notification_receipts_notification] FOREIGN KEY([notification_id])
REFERENCES [support].[notifications] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [support].[notification_receipts] CHECK CONSTRAINT [FK_notification_receipts_notification]
GO
ALTER TABLE [support].[notification_receipts]  WITH CHECK ADD  CONSTRAINT [FK_notification_receipts_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [support].[notification_receipts] CHECK CONSTRAINT [FK_notification_receipts_user]
GO
ALTER TABLE [support].[support_tickets]  WITH CHECK ADD  CONSTRAINT [FK_support_tickets_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [support].[support_tickets] CHECK CONSTRAINT [FK_support_tickets_user]
GO
ALTER TABLE [support].[ticket_attachments]  WITH CHECK ADD  CONSTRAINT [FK_ticket_attachments_ticket] FOREIGN KEY([ticket_id])
REFERENCES [support].[support_tickets] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [support].[ticket_attachments] CHECK CONSTRAINT [FK_ticket_attachments_ticket]
GO
ALTER TABLE [support].[ticket_messages]  WITH CHECK ADD  CONSTRAINT [FK_ticket_messages_ticket] FOREIGN KEY([ticket_id])
REFERENCES [support].[support_tickets] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [support].[ticket_messages] CHECK CONSTRAINT [FK_ticket_messages_ticket]
GO
ALTER TABLE [wallet].[balance_snapshots]  WITH CHECK ADD  CONSTRAINT [FK_balance_snapshots_wallet] FOREIGN KEY([wallet_id])
REFERENCES [wallet].[wallets] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [wallet].[balance_snapshots] CHECK CONSTRAINT [FK_balance_snapshots_wallet]
GO
ALTER TABLE [wallet].[wallet_holds]  WITH CHECK ADD  CONSTRAINT [FK_wallet_holds_wallet] FOREIGN KEY([wallet_id])
REFERENCES [wallet].[wallets] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [wallet].[wallet_holds] CHECK CONSTRAINT [FK_wallet_holds_wallet]
GO
ALTER TABLE [wallet].[wallet_ledger_entries]  WITH CHECK ADD  CONSTRAINT [FK_wallet_ledger_wallet] FOREIGN KEY([wallet_id])
REFERENCES [wallet].[wallets] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [wallet].[wallet_ledger_entries] CHECK CONSTRAINT [FK_wallet_ledger_wallet]
GO
ALTER TABLE [wallet].[wallets]  WITH CHECK ADD  CONSTRAINT [FK_wallets_user] FOREIGN KEY([user_id])
REFERENCES [core].[users] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [wallet].[wallets] CHECK CONSTRAINT [FK_wallets_user]
GO
ALTER TABLE [admin].[audit_logs]  WITH CHECK ADD  CONSTRAINT [CK_audit_logs_meta] CHECK  (([meta_json] IS NULL OR isjson([meta_json])=(1)))
GO
ALTER TABLE [admin].[audit_logs] CHECK CONSTRAINT [CK_audit_logs_meta]
GO
ALTER TABLE [core].[otp_requests]  WITH CHECK ADD  CONSTRAINT [CK_otp_requests_channel] CHECK  (([channel]=N'SMS' OR [channel]=N'EMAIL'))
GO
ALTER TABLE [core].[otp_requests] CHECK CONSTRAINT [CK_otp_requests_channel]
GO
ALTER TABLE [core].[user_devices]  WITH CHECK ADD  CONSTRAINT [CK_user_devices_platform] CHECK  (([platform]=N'IOS' OR [platform]=N'ANDROID' OR [platform]=N'WEB'))
GO
ALTER TABLE [core].[user_devices] CHECK CONSTRAINT [CK_user_devices_platform]
GO
ALTER TABLE [core].[users]  WITH CHECK ADD  CONSTRAINT [CK_users_status] CHECK  (([status]=N'BANNED' OR [status]=N'LOCKED' OR [status]=N'ACTIVE'))
GO
ALTER TABLE [core].[users] CHECK CONSTRAINT [CK_users_status]
GO
ALTER TABLE [game].[game_assets]  WITH CHECK ADD  CONSTRAINT [CK_game_assets_type] CHECK  (([type]=N'SCREENSHOT' OR [type]=N'BANNER' OR [type]=N'THUMBNAIL'))
GO
ALTER TABLE [game].[game_assets] CHECK CONSTRAINT [CK_game_assets_type]
GO
ALTER TABLE [game].[game_rooms]  WITH CHECK ADD  CONSTRAINT [CK_game_rooms_mode] CHECK  (([mode]=N'CHIP' OR [mode]=N'DEMO'))
GO
ALTER TABLE [game].[game_rooms] CHECK CONSTRAINT [CK_game_rooms_mode]
GO
ALTER TABLE [game].[game_rooms]  WITH CHECK ADD  CONSTRAINT [CK_game_rooms_status] CHECK  (([status]=N'MAINTENANCE' OR [status]=N'ACTIVE'))
GO
ALTER TABLE [game].[game_rooms] CHECK CONSTRAINT [CK_game_rooms_status]
GO
ALTER TABLE [game].[game_rule_sets]  WITH CHECK ADD  CONSTRAINT [CK_game_rule_sets_json] CHECK  ((isjson([config_json])=(1)))
GO
ALTER TABLE [game].[game_rule_sets] CHECK CONSTRAINT [CK_game_rule_sets_json]
GO
ALTER TABLE [game].[games]  WITH CHECK ADD  CONSTRAINT [CK_games_status] CHECK  (([status]=N'COMINGSOON' OR [status]=N'MAINTENANCE' OR [status]=N'ACTIVE'))
GO
ALTER TABLE [game].[games] CHECK CONSTRAINT [CK_games_status]
GO
ALTER TABLE [game].[jackpot_pools]  WITH CHECK ADD  CONSTRAINT [CK_jackpot_pools_nonneg] CHECK  (([pool_balance]>=(0) AND [contribution_rate]>=(0)))
GO
ALTER TABLE [game].[jackpot_pools] CHECK CONSTRAINT [CK_jackpot_pools_nonneg]
GO
ALTER TABLE [game].[leaderboards]  WITH CHECK ADD  CONSTRAINT [CK_leaderboards_scope] CHECK  (([scope]=N'MONTHLY' OR [scope]=N'WEEKLY' OR [scope]=N'DAILY'))
GO
ALTER TABLE [game].[leaderboards] CHECK CONSTRAINT [CK_leaderboards_scope]
GO
ALTER TABLE [game].[odds_profiles]  WITH CHECK ADD  CONSTRAINT [CK_odds_profiles_json] CHECK  ((isjson([params_json])=(1)))
GO
ALTER TABLE [game].[odds_profiles] CHECK CONSTRAINT [CK_odds_profiles_json]
GO
ALTER TABLE [payment].[deposit_orders]  WITH CHECK ADD  CONSTRAINT [CK_deposit_orders_status] CHECK  (([status]=N'EXPIRED' OR [status]=N'FAILED' OR [status]=N'SUCCESS' OR [status]=N'PENDING'))
GO
ALTER TABLE [payment].[deposit_orders] CHECK CONSTRAINT [CK_deposit_orders_status]
GO
ALTER TABLE [payment].[deposit_packages]  WITH CHECK ADD  CONSTRAINT [CK_deposit_packages_nonneg] CHECK  (([price_amount]>=(0) AND [chip_amount]>(0) AND [bonus_chip]>=(0)))
GO
ALTER TABLE [payment].[deposit_packages] CHECK CONSTRAINT [CK_deposit_packages_nonneg]
GO
ALTER TABLE [payment].[payment_gateway_configs]  WITH CHECK ADD  CONSTRAINT [CK_payment_gateway_configs_mode] CHECK  (([mode]=N'PROD' OR [mode]=N'SANDBOX'))
GO
ALTER TABLE [payment].[payment_gateway_configs] CHECK CONSTRAINT [CK_payment_gateway_configs_mode]
GO
ALTER TABLE [payment].[payout_jobs]  WITH CHECK ADD  CONSTRAINT [CK_payout_jobs_status] CHECK  (([status]=N'FAILED' OR [status]=N'PAID' OR [status]=N'SENT' OR [status]=N'CREATED'))
GO
ALTER TABLE [payment].[payout_jobs] CHECK CONSTRAINT [CK_payout_jobs_status]
GO
ALTER TABLE [payment].[withdraw_requests]  WITH CHECK ADD  CONSTRAINT [CK_withdraw_requests_amount] CHECK  (([amount_chip]>(0)))
GO
ALTER TABLE [payment].[withdraw_requests] CHECK CONSTRAINT [CK_withdraw_requests_amount]
GO
ALTER TABLE [payment].[withdraw_requests]  WITH CHECK ADD  CONSTRAINT [CK_withdraw_requests_status] CHECK  (([status]=N'FAILED' OR [status]=N'PAID' OR [status]=N'REJECTED' OR [status]=N'APPROVED' OR [status]=N'PENDING_REVIEW'))
GO
ALTER TABLE [payment].[withdraw_requests] CHECK CONSTRAINT [CK_withdraw_requests_status]
GO
ALTER TABLE [promo].[mission_progress]  WITH CHECK ADD  CONSTRAINT [CK_mission_progress_json] CHECK  ((isjson([progress_json])=(1)))
GO
ALTER TABLE [promo].[mission_progress] CHECK CONSTRAINT [CK_mission_progress_json]
GO
ALTER TABLE [promo].[mission_progress]  WITH CHECK ADD  CONSTRAINT [CK_mission_progress_status] CHECK  (([status]=N'CLAIMED' OR [status]=N'COMPLETED' OR [status]=N'IN_PROGRESS'))
GO
ALTER TABLE [promo].[mission_progress] CHECK CONSTRAINT [CK_mission_progress_status]
GO
ALTER TABLE [promo].[missions]  WITH CHECK ADD  CONSTRAINT [CK_missions_period] CHECK  (([period]=N'WEEKLY' OR [period]=N'DAILY'))
GO
ALTER TABLE [promo].[missions] CHECK CONSTRAINT [CK_missions_period]
GO
ALTER TABLE [promo].[missions]  WITH CHECK ADD  CONSTRAINT [CK_missions_target_json] CHECK  ((isjson([target_json])=(1)))
GO
ALTER TABLE [promo].[missions] CHECK CONSTRAINT [CK_missions_target_json]
GO
ALTER TABLE [promo].[promotion_claims]  WITH CHECK ADD  CONSTRAINT [CK_promotion_claims_current_wager] CHECK  (([current_wager]>=(0)))
GO
ALTER TABLE [promo].[promotion_claims] CHECK CONSTRAINT [CK_promotion_claims_current_wager]
GO
ALTER TABLE [promo].[promotion_claims]  WITH CHECK ADD  CONSTRAINT [CK_promotion_claims_chip] CHECK  (([granted_chip]>=(0)))
GO
ALTER TABLE [promo].[promotion_claims] CHECK CONSTRAINT [CK_promotion_claims_chip]
GO
ALTER TABLE [promo].[promotion_claims]  WITH CHECK ADD  CONSTRAINT [CK_promotion_claims_required_wager] CHECK  (([required_wager]>=(0)))
GO
ALTER TABLE [promo].[promotion_claims] CHECK CONSTRAINT [CK_promotion_claims_required_wager]
GO
ALTER TABLE [promo].[promotion_claims]  WITH CHECK ADD  CONSTRAINT [CK_promotion_claims_wagering_status] CHECK  (([wagering_status]=N'LOCKED' OR [wagering_status]=N'COMPLETED' OR [wagering_status]=N'EXPIRED'))
GO
ALTER TABLE [promo].[promotion_claims] CHECK CONSTRAINT [CK_promotion_claims_wagering_status]
GO
ALTER TABLE [promo].[promotion_rules]  WITH CHECK ADD  CONSTRAINT [CK_promotion_rules_json] CHECK  ((isjson([params_json])=(1)))
GO
ALTER TABLE [promo].[promotion_rules] CHECK CONSTRAINT [CK_promotion_rules_json]
GO
ALTER TABLE [promo].[user_vip]  WITH CHECK ADD  CONSTRAINT [CK_user_vip_points] CHECK  (([vip_points]>=(0)))
GO
ALTER TABLE [promo].[user_vip] CHECK CONSTRAINT [CK_user_vip_points]
GO
ALTER TABLE [promo].[vip_tiers]  WITH CHECK ADD  CONSTRAINT [CK_vip_tiers_json] CHECK  ((isjson([benefits_json])=(1)))
GO
ALTER TABLE [promo].[vip_tiers] CHECK CONSTRAINT [CK_vip_tiers_json]
GO
ALTER TABLE [risk].[risk_cases]  WITH CHECK ADD  CONSTRAINT [CK_risk_cases_status] CHECK  (([status]=N'CLOSED' OR [status]=N'IN_PROGRESS' OR [status]=N'OPEN'))
GO
ALTER TABLE [risk].[risk_cases] CHECK CONSTRAINT [CK_risk_cases_status]
GO
ALTER TABLE [risk].[risk_events]  WITH CHECK ADD  CONSTRAINT [CK_risk_events_meta] CHECK  (([meta_json] IS NULL OR isjson([meta_json])=(1)))
GO
ALTER TABLE [risk].[risk_events] CHECK CONSTRAINT [CK_risk_events_meta]
GO
ALTER TABLE [risk].[risk_events]  WITH CHECK ADD  CONSTRAINT [CK_risk_events_severity] CHECK  (([severity]=N'HIGH' OR [severity]=N'MED' OR [severity]=N'LOW'))
GO
ALTER TABLE [risk].[risk_events] CHECK CONSTRAINT [CK_risk_events_severity]
GO
ALTER TABLE [risk].[risk_events]  WITH CHECK ADD  CONSTRAINT [CK_risk_events_status] CHECK  (([status]=N'RESOLVED' OR [status]=N'ACK' OR [status]=N'OPEN'))
GO
ALTER TABLE [risk].[risk_events] CHECK CONSTRAINT [CK_risk_events_status]
GO
ALTER TABLE [risk].[risk_rules]  WITH CHECK ADD  CONSTRAINT [CK_risk_rules_json] CHECK  ((isjson([params_json])=(1)))
GO
ALTER TABLE [risk].[risk_rules] CHECK CONSTRAINT [CK_risk_rules_json]
GO
ALTER TABLE [support].[device_tokens]  WITH CHECK ADD  CONSTRAINT [CK_device_tokens_platform] CHECK  (([platform]=N'IOS' OR [platform]=N'ANDROID'))
GO
ALTER TABLE [support].[device_tokens] CHECK CONSTRAINT [CK_device_tokens_platform]
GO
ALTER TABLE [support].[notifications]  WITH CHECK ADD  CONSTRAINT [CK_notifications_payload] CHECK  (([payload_json] IS NULL OR isjson([payload_json])=(1)))
GO
ALTER TABLE [support].[notifications] CHECK CONSTRAINT [CK_notifications_payload]
GO
ALTER TABLE [support].[support_tickets]  WITH CHECK ADD  CONSTRAINT [CK_support_tickets_priority] CHECK  (([priority]=N'HIGH' OR [priority]=N'MED' OR [priority]=N'LOW'))
GO
ALTER TABLE [support].[support_tickets] CHECK CONSTRAINT [CK_support_tickets_priority]
GO
ALTER TABLE [support].[support_tickets]  WITH CHECK ADD  CONSTRAINT [CK_support_tickets_status] CHECK  (([status]=N'RESOLVED' OR [status]=N'IN_PROGRESS' OR [status]=N'OPEN'))
GO
ALTER TABLE [support].[support_tickets] CHECK CONSTRAINT [CK_support_tickets_status]
GO
ALTER TABLE [support].[ticket_messages]  WITH CHECK ADD  CONSTRAINT [CK_ticket_messages_sender] CHECK  (([sender_type]=N'ADMIN' OR [sender_type]=N'USER'))
GO
ALTER TABLE [support].[ticket_messages] CHECK CONSTRAINT [CK_ticket_messages_sender]
GO
ALTER TABLE [wallet].[wallet_holds]  WITH CHECK ADD  CONSTRAINT [CK_wallet_holds_amount] CHECK  (([amount]>(0)))
GO
ALTER TABLE [wallet].[wallet_holds] CHECK CONSTRAINT [CK_wallet_holds_amount]
GO
ALTER TABLE [wallet].[wallet_holds]  WITH CHECK ADD  CONSTRAINT [CK_wallet_holds_status] CHECK  (([status]=N'CONSUMED' OR [status]=N'RELEASED' OR [status]=N'HELD'))
GO
ALTER TABLE [wallet].[wallet_holds] CHECK CONSTRAINT [CK_wallet_holds_status]
GO
ALTER TABLE [wallet].[wallet_ledger_entries]  WITH CHECK ADD  CONSTRAINT [CK_wallet_ledger_amount] CHECK  (([amount]>(0)))
GO
ALTER TABLE [wallet].[wallet_ledger_entries] CHECK CONSTRAINT [CK_wallet_ledger_amount]
GO
ALTER TABLE [wallet].[wallet_ledger_entries]  WITH CHECK ADD  CONSTRAINT [CK_wallet_ledger_dir] CHECK  (([direction]=N'CREDIT' OR [direction]=N'DEBIT'))
GO
ALTER TABLE [wallet].[wallet_ledger_entries] CHECK CONSTRAINT [CK_wallet_ledger_dir]
GO
ALTER TABLE [wallet].[wallets]  WITH CHECK ADD  CONSTRAINT [CK_wallets_nonneg] CHECK  (([available_balance]>=(0) AND [held_balance]>=(0) AND [lifetime_earned]>=(0)))
GO
ALTER TABLE [wallet].[wallets] CHECK CONSTRAINT [CK_wallets_nonneg]
GO
/****** Object:  StoredProcedure [payment].[sp_deposit_mark_success_and_credit]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE   PROCEDURE [payment].[sp_deposit_mark_success_and_credit]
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
/****** Object:  StoredProcedure [wallet].[sp_wallet_apply_ledger]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE   PROCEDURE [wallet].[sp_wallet_apply_ledger]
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
/****** Object:  StoredProcedure [wallet].[sp_wallet_create_for_user]    Script Date: 3/18/2026 12:57:37 AM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
/* ============================================================
   13) STORED PROCEDURES (WALLET + PAYMENT)
   ============================================================ */

CREATE   PROCEDURE [wallet].[sp_wallet_create_for_user]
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

USE [CasinoSimPlatform_Core]
GO

/* ============================================================
   14) CUSTOM PATCH - BANKING / WITHDRAW / PROMO / HILO_DT
   ============================================================ */

/* 14.1 - Bo sung cot lien ket ngan hang cho user */
IF COL_LENGTH('core.users', 'bank_account_name') IS NULL
    ALTER TABLE [core].[users] ADD [bank_account_name] NVARCHAR(120) NULL;
GO
IF COL_LENGTH('core.users', 'bank_account_name_locked_at') IS NULL
    ALTER TABLE [core].[users] ADD [bank_account_name_locked_at] DATETIME2(3) NULL;
GO
IF COL_LENGTH('core.users', 'bank_code') IS NULL
    ALTER TABLE [core].[users] ADD [bank_code] NVARCHAR(50) NULL;
GO
IF COL_LENGTH('core.users', 'bank_name') IS NULL
    ALTER TABLE [core].[users] ADD [bank_name] NVARCHAR(100) NULL;
GO
IF COL_LENGTH('core.users', 'bank_account_no') IS NULL
    ALTER TABLE [core].[users] ADD [bank_account_no] NVARCHAR(50) NULL;
GO
IF COL_LENGTH('core.users', 'bank_linked_at') IS NULL
    ALTER TABLE [core].[users] ADD [bank_linked_at] DATETIME2(3) NULL;
GO

/* 14.2 - Bo sung bao mat rut tien */
IF COL_LENGTH('core.user_credentials', 'withdraw_password_hash') IS NULL
    ALTER TABLE [core].[user_credentials] ADD [withdraw_password_hash] NVARCHAR(255) NULL;
GO
IF COL_LENGTH('core.user_credentials', 'withdraw_password_changed_at') IS NULL
    ALTER TABLE [core].[user_credentials] ADD [withdraw_password_changed_at] DATETIME2(3) NULL;
GO
IF COL_LENGTH('core.user_credentials', 'withdraw_failed_attempts') IS NULL
    ALTER TABLE [core].[user_credentials] ADD [withdraw_failed_attempts] INT NOT NULL CONSTRAINT [DF_core_user_credentials_withdraw_failed_attempts] DEFAULT ((0));
GO
IF COL_LENGTH('core.user_credentials', 'withdraw_locked_until') IS NULL
    ALTER TABLE [core].[user_credentials] ADD [withdraw_locked_until] DATETIME2(3) NULL;
GO

/* 14.3 - Snapshot thong tin ngan hang tai thoi diem tao lenh rut */
IF COL_LENGTH('payment.withdraw_requests', 'bank_code') IS NULL
    ALTER TABLE [payment].[withdraw_requests] ADD [bank_code] NVARCHAR(50) NULL;
GO
IF COL_LENGTH('payment.withdraw_requests', 'bank_name') IS NULL
    ALTER TABLE [payment].[withdraw_requests] ADD [bank_name] NVARCHAR(100) NULL;
GO
IF COL_LENGTH('payment.withdraw_requests', 'bank_account_no') IS NULL
    ALTER TABLE [payment].[withdraw_requests] ADD [bank_account_no] NVARCHAR(50) NULL;
GO
IF COL_LENGTH('payment.withdraw_requests', 'bank_account_name') IS NULL
    ALTER TABLE [payment].[withdraw_requests] ADD [bank_account_name] NVARCHAR(120) NULL;
GO

/* 14.4 - Dam bao HiLo dien tu va tai san game co mat trong DB */
IF NOT EXISTS (
    SELECT 1 FROM [game].[game_categories] WHERE [code] = N'ELECTRONIC'
)
BEGIN
    INSERT INTO [game].[game_categories]
    (
        [code], [name], [icon_url], [banner_url], [display_order], [is_active]
    )
    VALUES
    (
        N'ELECTRONIC',
        N'Điện tử',
        N'/client/img/cat/card.png',
        N'/client/img/cat/card.png',
        4,
        1
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM [game].[game_types] WHERE [code] = N'HILO_DT'
)
BEGIN
    INSERT INTO [game].[game_types]
    (
        [code], [name], [description], [is_active]
    )
    VALUES
    (
        N'HILO_DT',
        N'HiLo điện tử',
        N'HiLo lật bài điện tử',
        1
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM [game].[games] WHERE [code] = N'HILO_DT_01'
)
BEGIN
    INSERT INTO [game].[games]
    (
        [code], [name], [thumbnail_url], [banner_url],
        [category_id], [provider_id], [game_type_id],
        [status], [min_bet], [max_bet], [has_demo], [created_at], [updated_at]
    )
    SELECT
        N'HILO_DT_01',
        N'HiLo - Lật bài',
        N'/client/img/games/hilo.jpg',
        N'/client/img/banner/hilo.jpg',
        c.[id],
        p.[id],
        t.[id],
        N'ACTIVE',
        10,
        20000,
        1,
        SYSUTCDATETIME(),
        NULL
    FROM [game].[game_categories] c
    CROSS JOIN [game].[game_providers] p
    CROSS JOIN [game].[game_types] t
    WHERE c.[code] = N'ELECTRONIC'
      AND p.[code] = N'INTERNAL'
      AND t.[code] = N'HILO_DT';
END
GO

UPDATE g
SET
    g.[category_id] = c.[id],
    g.[game_type_id] = t.[id],
    g.[updated_at] = SYSUTCDATETIME()
FROM [game].[games] g
JOIN [game].[game_categories] c ON c.[code] = N'ELECTRONIC'
JOIN [game].[game_types] t ON t.[code] = N'HILO_DT'
WHERE g.[code] = N'HILO_DT_01';
GO

IF NOT EXISTS (
    SELECT 1
    FROM [game].[game_assets] a
    JOIN [game].[games] g ON g.[id] = a.[game_id]
    WHERE g.[code] = N'HILO_DT_01'
      AND a.[type] = N'THUMBNAIL'
)
BEGIN
    INSERT INTO [game].[game_assets]([game_id], [type], [url], [sort_order])
    SELECT g.[id], N'THUMBNAIL', N'/client/img/games/hilo.jpg', 0
    FROM [game].[games] g
    WHERE g.[code] = N'HILO_DT_01';
END
GO

IF NOT EXISTS (
    SELECT 1
    FROM [game].[game_assets] a
    JOIN [game].[games] g ON g.[id] = a.[game_id]
    WHERE g.[code] = N'HILO_DT_01'
      AND a.[type] = N'BANNER'
)
BEGIN
    INSERT INTO [game].[game_assets]([game_id], [type], [url], [sort_order])
    SELECT g.[id], N'BANNER', N'/client/img/banner/hilo.jpg', 0
    FROM [game].[games] g
    WHERE g.[code] = N'HILO_DT_01';
END
GO

/* 14.5 - Seed du lieu khuyen mai */
IF NOT EXISTS (
    SELECT 1 FROM [promo].[promotions] WHERE [code] = N'FIRST_DEPOSIT_100K_59K'
)
BEGIN
    INSERT INTO [promo].[promotions]
    (
        [code], [name], [thumbnail_url], [banner_url], [start_at], [end_at], [is_active], [description]
    )
    VALUES
    (
        N'FIRST_DEPOSIT_100K_59K',
        N'Nạp đầu 100K tặng 59K',
        N'/client/img/cat/card.png',
        N'/client/img/banner/casino.jpg',
        CAST(N'2026-01-01T00:00:00.000' AS DATETIME2(3)),
        CAST(N'2030-12-31T23:59:59.000' AS DATETIME2(3)),
        1,
        N'Thưởng cho người chơi nạp lần đầu từ 100.000 VND. Tiền thưởng tham chiếu 59.000 VND, dùng để quy đổi chip theo cấu hình hệ thống.'
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM [promo].[promotions] WHERE [code] = N'RELOAD_200K_20K'
)
BEGIN
    INSERT INTO [promo].[promotions]
    (
        [code], [name], [thumbnail_url], [banner_url], [start_at], [end_at], [is_active], [description]
    )
    VALUES
    (
        N'RELOAD_200K_20K',
        N'Nạp lại 200K tặng 20K',
        N'/client/img/cat/card.png',
        N'/client/img/banner/slots.jpg',
        CAST(N'2026-01-01T00:00:00.000' AS DATETIME2(3)),
        CAST(N'2030-12-31T23:59:59.000' AS DATETIME2(3)),
        1,
        N'Khuyến mãi nạp lại áp dụng cho người chơi đã có lịch sử nạp trước đó. Bonus tham chiếu 20.000 VND.'
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM [promo].[promotions] WHERE [code] = N'WEEKEND_REBATE_5'
)
BEGIN
    INSERT INTO [promo].[promotions]
    (
        [code], [name], [thumbnail_url], [banner_url], [start_at], [end_at], [is_active], [description]
    )
    VALUES
    (
        N'WEEKEND_REBATE_5',
        N'Hoàn trả cuối tuần 5%',
        N'/client/img/cat/card.png',
        N'/client/img/banner/card.jpg',
        CAST(N'2026-01-01T00:00:00.000' AS DATETIME2(3)),
        CAST(N'2030-12-31T23:59:59.000' AS DATETIME2(3)),
        1,
        N'Hoàn trả dựa trên tổng thua hợp lệ cuối tuần, áp dụng giới hạn thưởng theo cấu hình rule.'
    );
END
GO

IF NOT EXISTS (
    SELECT 1
    FROM [promo].[promotion_rules] r
    JOIN [promo].[promotions] p ON p.[id] = r.[promotion_id]
    WHERE p.[code] = N'FIRST_DEPOSIT_100K_59K'
      AND r.[rule_type] = N'FIRST_DEPOSIT'
)
BEGIN
    INSERT INTO [promo].[promotion_rules]
    (
        [promotion_id], [rule_type], [params_json], [max_claims_per_user]
    )
    SELECT
        p.[id],
        N'FIRST_DEPOSIT',
        N'{"minDeposit":100000,"bonusAmount":59000,"bonusChip":5900,"wagerMultiplier":5,"expiryDays":7,"firstDepositOnly":true}',
        1
    FROM [promo].[promotions] p
    WHERE p.[code] = N'FIRST_DEPOSIT_100K_59K';
END
GO

IF NOT EXISTS (
    SELECT 1
    FROM [promo].[promotion_rules] r
    JOIN [promo].[promotions] p ON p.[id] = r.[promotion_id]
    WHERE p.[code] = N'RELOAD_200K_20K'
      AND r.[rule_type] = N'RELOAD_DEPOSIT'
)
BEGIN
    INSERT INTO [promo].[promotion_rules]
    (
        [promotion_id], [rule_type], [params_json], [max_claims_per_user]
    )
    SELECT
        p.[id],
        N'RELOAD_DEPOSIT',
        N'{"minDeposit":200000,"bonusAmount":20000,"bonusChip":2000,"wagerMultiplier":8,"expiryDays":3,"claimPeriod":"DAILY"}',
        1
    FROM [promo].[promotions] p
    WHERE p.[code] = N'RELOAD_200K_20K';
END
GO

IF NOT EXISTS (
    SELECT 1
    FROM [promo].[promotion_rules] r
    JOIN [promo].[promotions] p ON p.[id] = r.[promotion_id]
    WHERE p.[code] = N'WEEKEND_REBATE_5'
      AND r.[rule_type] = N'LOSS_REBATE'
)
BEGIN
    INSERT INTO [promo].[promotion_rules]
    (
        [promotion_id], [rule_type], [params_json], [max_claims_per_user]
    )
    SELECT
        p.[id],
        N'LOSS_REBATE',
        N'{"rebateRate":0.05,"minLoss":100000,"maxBonusChip":10000,"settlement":"WEEKLY","wagerMultiplier":1}',
        1
    FROM [promo].[promotions] p
    WHERE p.[code] = N'WEEKEND_REBATE_5';
END
GO

IF NOT EXISTS (
    SELECT 1 FROM [promo].[missions] WHERE [code] = N'DAILY_LOGIN'
)
BEGIN
    INSERT INTO [promo].[missions]
    (
        [code], [name], [thumbnail_url], [banner_url], [period], [target_json], [reward_chip], [is_active]
    )
    VALUES
    (
        N'DAILY_LOGIN',
        N'Đăng nhập mỗi ngày',
        N'/client/img/cat/card.png',
        N'/client/img/banner/casino.jpg',
        N'DAILY',
        N'{"action":"LOGIN","count":1}',
        100,
        1
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM [promo].[missions] WHERE [code] = N'DAILY_DEPOSIT_100K'
)
BEGIN
    INSERT INTO [promo].[missions]
    (
        [code], [name], [thumbnail_url], [banner_url], [period], [target_json], [reward_chip], [is_active]
    )
    VALUES
    (
        N'DAILY_DEPOSIT_100K',
        N'Nạp 100K mỗi ngày',
        N'/client/img/cat/card.png',
        N'/client/img/banner/slots.jpg',
        N'DAILY',
        N'{"action":"DEPOSIT","minAmount":100000,"count":1}',
        300,
        1
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM [promo].[missions] WHERE [code] = N'WEEKLY_VALID_BET_500K'
)
BEGIN
    INSERT INTO [promo].[missions]
    (
        [code], [name], [thumbnail_url], [banner_url], [period], [target_json], [reward_chip], [is_active]
    )
    VALUES
    (
        N'WEEKLY_VALID_BET_500K',
        N'Cược hợp lệ 500K / tuần',
        N'/client/img/cat/card.png',
        N'/client/img/banner/card.jpg',
        N'WEEKLY',
        N'{"action":"VALID_BET","minAmount":500000}',
        1000,
        1
    );
END
GO

USE [master]
GO
ALTER DATABASE [CasinoSimPlatform_Core] SET  READ_WRITE 
GO
