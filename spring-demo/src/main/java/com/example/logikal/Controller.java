package com.example.logikal;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.logikal.Entity.Ftrip;
import com.example.logikal.model.QuestionRequest;
import com.example.logikal.model.TripResponse;
import com.example.logikal.repo.Ftriprepo;
import com.example.logikal.ser.Tripservice;


@RestController

@RequestMapping("/trip")
public class Controller {
	@Autowired Tripservice tripservice;
	@Autowired Ftriprepo ftriprepo;
	

	 @PostMapping("/create")
	    public TripResponse createTrip(@RequestBody QuestionRequest request) {

		    return tripservice.processQuestion(request.getQuestion());
	        
	    }
	 
	 @PostMapping("/voice/create")
	 public TripResponse createTripFromVoice(@RequestParam("file") MultipartFile file) {

	     String text = tripservice.voiceToText(file);

	     System.out.println("Converted Text: " + text);

	     return tripservice.processQuestion(text);
	 }
	 
	 @GetMapping("/gettrips")
	 public List<Ftrip> getTrips() {
	     return ftriprepo.findAll();
	 }
	 
}
