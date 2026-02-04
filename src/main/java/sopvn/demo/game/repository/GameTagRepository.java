package sopvn.demo.game.repository;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import sopvn.demo.game.dto.GameTag;
import sopvn.demo.game.dto.PageView;
import sopvn.demo.game.mapper.*;

public class GameTagRepository {
	private static GameTagRepository _instance = null;
	private JdbcTemplate db;

	public static GameTagRepository Instance() {
		if (_instance == null) {
			_instance = new GameTagRepository();
		}
		return _instance;
	}

	private GameTagRepository() {
		DriverManagerDataSource dataSource = new DriverManagerDataSource();
		dataSource.setDriverClassName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
		dataSource.setUrl(
				"jdbc:sqlserver://localhost:1433;databaseName=CasinoSimPlatform;encrypt=true;trustServerCertificate=true");
		dataSource.setUsername("sa");
		dataSource.setPassword("123456789");
		db = new JdbcTemplate(dataSource);
	}

	public List<GameTag> GetListGameTagPaging(PageView pageItem) {
		try {
			int count = db.queryForObject("select count(*) from game.game_tags", Integer.class);
			int totalPage = (int) Math.ceil((double) count / pageItem.getPageSize());
			pageItem.setTotalPage(totalPage);
			int offset = pageItem.getPageCurrent() * pageItem.getPageSize();
			return db.query(
					"select id, isnull(code, '') as code, isnull(name, '') as name "
							+ "from game.game_tags order by id desc offset ? rows fetch next ? rows only",
					new GameTagMapper(), offset, pageItem.getPageSize());
		} catch (Exception e) {
			throw new RuntimeException("Error when paging game tags", e);
		}
	}
}
