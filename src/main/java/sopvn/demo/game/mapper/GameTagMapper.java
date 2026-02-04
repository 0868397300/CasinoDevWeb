package sopvn.demo.game.mapper;

import java.sql.ResultSet;
import java.sql.SQLException;

import org.springframework.jdbc.core.RowMapper;

import sopvn.demo.game.dto.GameTag;
import sopvn.demo.game.util.StringValue;

public final class GameTagMapper implements RowMapper<GameTag>{

	@Override
	public GameTag mapRow(ResultSet rs, int rowNum) throws SQLException {
		GameTag item = new GameTag();
		item.setId(rs.getInt(StringValue.GAMETAG_ID_COL));
		item.setCode(rs.getString(StringValue.GAMETAG_CODE_COL));
		item.setName(rs.getString(StringValue.GAMETAG_NAME_COL));
		return item;
	}

}
