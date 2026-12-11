package com.sep.parkingservice.vehicle;

import java.util.List;

import com.sep.parkingservice.order.ParkingOrderRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * The logged-in user's vehicles (license plates). The user id always comes from the login token.
 */
@RestController
@RequestMapping("/api/parking/vehicles")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleRepository vehicles;
    private final ParkingOrderRepository orders;

    public record VehicleRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9 -]{2,15}", message = "must be 2 to 15 letters and digits")
            String licensePlate) {
    }

    public record VehicleResponse(Long id, String licensePlate) {
    }

    @GetMapping
    public List<VehicleResponse> myVehicles(@AuthenticationPrincipal Jwt jwt) {
        return vehicles.findByUserId(userId(jwt)).stream()
                .map(v -> new VehicleResponse(v.getId(), v.getLicensePlate()))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody VehicleRequest request) {
        // "bg 123-ab" and "BG123AB" are the same plate
        String plate = request.licensePlate().toUpperCase().replaceAll("[ -]", "");
        Long userId = userId(jwt);
        if (vehicles.existsByUserIdAndLicensePlate(userId, plate)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already added this vehicle");
        }
        Vehicle vehicle = new Vehicle();
        vehicle.setUserId(userId);
        vehicle.setLicensePlate(plate);
        vehicle = vehicles.save(vehicle);
        return new VehicleResponse(vehicle.getId(), vehicle.getLicensePlate());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        Vehicle vehicle = vehicles.findByIdAndUserId(id, userId(jwt))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));
        // orders and sessions point to the vehicle and must stay in the history
        if (orders.existsByVehicleId(vehicle.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A vehicle with parking history cannot be deleted");
        }
        vehicles.delete(vehicle);
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
