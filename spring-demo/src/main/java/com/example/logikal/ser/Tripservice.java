package com.example.logikal.ser;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.client.WebClient;

import com.example.logikal.Entity.Trip;
import com.example.logikal.Entity.Vehicle;
import com.example.logikal.Entity.WhDistance;
import com.example.logikal.Entity.Ftrip;
import com.example.logikal.exception.BusinessException;
import com.example.logikal.model.TripCommand;
import com.example.logikal.model.TripResponse;
import com.example.logikal.repo.Distancerepo;
import com.example.logikal.repo.Triprepo;
import com.example.logikal.repo.Vehiclerepo;
import com.example.logikal.repo.Ftriprepo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.joestelmach.natty.Parser;

@Service
public class Tripservice {

    @Autowired
    private Triprepo triprepo;

    @Autowired
    private Distancerepo distancerepo;

    @Autowired
    private Vehiclerepo vehiclerepo;

    @Autowired
    private Ftriprepo ftriprepo;

    private final WebClient webClient = WebClient.create("http://localhost:11434");

    public TripResponse processQuestion(String question) {

        System.out.println("====================================");
        System.out.println("User Question: " + question);
        System.out.println("====================================");

        LocalDate today = LocalDate.now();

        String prompt = """
        You are a JSON generator.

        Return ONLY valid JSON. No explanation.

        Today's date: %s

        Format:
        {
          "startlocation": "string",
          "destination": "string",
          "vehicleId": null,
          "startTime": "yyyy-MM-ddTHH:mm:ss"
        }

        Convert:
        - today 5:10pm
        - tomorrow 9am
        - Always return full datetime 
        - If time not given → use 09:00:00 
        - If vehicle not mentioned → null

        Text: %s
        """.formatted(today, question);

        String aiResponse = callOllama(prompt);

        System.out.println("AI RESPONSE:");
        System.out.println(aiResponse);

        TripCommand command;
        try {
            command = parseJson(aiResponse);
        } catch (Exception e) {
            throw new BusinessException("AI parsing failed", "AI_PARSE_ERROR");
        }

        if (command.getStartlocation() == null || command.getDestination() == null) {
            throw new BusinessException("AI could not extract locations", "LOCATION_NOT_FOUND");
        }

        // TIME PARSING
        LocalDateTime start;
        String startTimeText = command.getStartTime();

        try {
            if (startTimeText == null || startTimeText.isBlank()) {
                start = LocalDateTime.now();
            } else {
                Parser parser = new Parser();
                Date date = parser.parse(startTimeText)
                        .get(0)
                        .getDates()
                        .get(0);

                start = date.toInstant()
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime();

                if (start.getYear() < LocalDate.now().getYear()) {
                    start = start.withYear(LocalDate.now().getYear());
                }
            }
        } catch (Exception e) {
            start = LocalDateTime.now();
        }

        System.out.println("Start Time: " + start);

        // VEHICLE SELECTION
        Vehicle vehicle;

        if (command.getVehicleId() != null && command.getVehicleId() > 0) {
            vehicle = vehiclerepo.findById(command.getVehicleId())
                    .orElseThrow(() -> new BusinessException("Vehicle not found", "VEHICLE_NOT_FOUND"));
        } else {
            List<Vehicle> vehicles = vehiclerepo.findByStatus("AVAILABLE");
            if (vehicles.isEmpty()) {
                throw new BusinessException("No vehicles available", "VEHICLE_NOT_AVAILABLE");
            }
            vehicle = vehicles.get(0);
        }

        // LICENSE CHECK
        if (vehicle.getLicenseExpiryDate() != null &&
                vehicle.getLicenseExpiryDate().isBefore(LocalDate.now())) {
            throw new BusinessException("Vehicle license expired", "VEHICLE_LICENSE_EXPIRED");
        }

        if (!"AVAILABLE".equalsIgnoreCase(vehicle.getStatus())) {
            throw new BusinessException("Vehicle not available", "VEHICLE_NOT_AVAILABLE");
        }

        // DISTANCE
        WhDistance distance = distancerepo
                .findByStartLocationAndDestination(
                        command.getStartlocation(),
                        command.getDestination());

        if (distance == null) {
            throw new BusinessException("Distance not found", "DISTANCE_NOT_FOUND");
        }

        double km = distance.getDistanceKm();

        // ETA
        long travelHours = (long) (km / 50);
        LocalDateTime arrival = start.plusHours(travelHours);

        // SAVE TRIP
        Trip trip = new Trip();
        trip.setStartLocation(command.getStartlocation());
        trip.setDestination(command.getDestination());
        trip.setStartTime(start);
        trip.setExpectedArrival(arrival);
        trip.setVehicleId(vehicle.getId());
        trip.setDistance(km);

        Trip savedTrip = triprepo.save(trip);

        // UPDATE VEHICLE
        vehicle.setStatus("RUNNING");
        vehiclerepo.save(vehicle);

        // SAVE FINAL TRIP
        Ftrip ftrip = new Ftrip();
        ftrip.setId(savedTrip.getId());
        ftrip.setStartLocation(savedTrip.getStartLocation());
        ftrip.setDestination(savedTrip.getDestination());
        ftrip.setVehicleNumber(vehicle.getVehicleNumber());
        ftrip.setDriverName(vehicle.getDriverName());
        ftrip.setStartTime(savedTrip.getStartTime());
        ftrip.setExpectedArrivalTime(savedTrip.getExpectedArrival());
        ftrip.setStatus("SCHEDULED");

        ftriprepo.save(ftrip);

        // RESPONSE
        TripResponse response = new TripResponse();
        response.setId(savedTrip.getId());
        response.setStartLocation(savedTrip.getStartLocation());
        response.setDestination(savedTrip.getDestination());
        response.setVehicleId(savedTrip.getVehicleId());
        response.setVehicleNumber(vehicle.getVehicleNumber());
        response.setDrivername(vehicle.getDriverName());
        response.setStartTime(savedTrip.getStartTime());
        response.setExpectedArrivalTime(savedTrip.getExpectedArrival());

        return response;
    }

    private String callOllama(String prompt) {
        try {
            ObjectMapper mapper = new ObjectMapper();

            Map<String, Object> request = new HashMap<>();
            request.put("model", "phi3");
            request.put("prompt", prompt);
            request.put("stream", false);
            request.put("format", "json");

            String raw = webClient.post()
                    .uri("/api/generate")
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            JsonNode node = mapper.readTree(raw);
            return node.get("response").asText();

        } catch (Exception e) {
            throw new BusinessException("Ollama connection failed", "OLLAMA_ERROR");
        }
    }

    private TripCommand parseJson(String aiResponse) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            return mapper.readValue(aiResponse, TripCommand.class);
        } catch (Exception e) {
            throw new BusinessException("Invalid JSON from AI", "AI_JSON_ERROR");
        }
    }

    public String voiceToText(MultipartFile file) {
        try {
            WebClient client = WebClient.create("http://localhost:11434");

            String response = client.post()
                    .uri("/api/transcribe")
                    .bodyValue(file.getBytes())
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            ObjectMapper mapper = new ObjectMapper();
            JsonNode node = mapper.readTree(response);

            return node.get("text").asText();

        } catch (Exception e) {
            throw new BusinessException("Whisper conversion failed", "VOICE_TO_TEXT_ERROR");
        }
    }
}