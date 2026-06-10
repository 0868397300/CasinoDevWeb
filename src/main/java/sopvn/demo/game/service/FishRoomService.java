package sopvn.demo.game.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.FishRoomEntity;
import sopvn.demo.game.repository.FishRoomRepository;

@Service
public class FishRoomService {
	@Autowired
	private FishRoomRepository fishRoomRepository;
	
}
