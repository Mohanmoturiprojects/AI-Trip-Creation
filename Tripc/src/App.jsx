import { useState, useEffect } from "react";
import "./App.css";
import { ToastContainer, toast } from "react-toastify";
import "react-toastify/dist/ReactToastify.css";

function App() {
  const [showSidebar, setShowSidebar] = useState(false);
  const [question, setQuestion] = useState("");
  const [trips, setTrips] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [isListening, setIsListening] = useState(false);

  // ✅ LOAD TRIPS WHEN PAGE LOADS
  useEffect(() => {
    fetchTrips();

    // Real-time updates every 10 seconds
    const interval = setInterval(fetchTrips, 10000);
    return () => clearInterval(interval);
  }, []);

  const fetchTrips = async () => {
    try {
      const res = await fetch("http://localhost:5555/trip/gettrips");
      const data = await res.json();
      setTrips(data);
    } catch (err) {
      console.log(err);
    }
  };

  // ✅ CREATE TRIP
 const createTrip = async () => {
  if (!question.trim()) return;

  setIsLoading(true);

  try {
    const response = await fetch("http://localhost:5555/trip/create", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ question: question }),
    });

    if (!response.ok) {
      const error = await response.json();
      throw new Error(error.message);
    }

    const data = await response.json();

    setTrips((prev) => [data, ...prev]);
    setQuestion("");
    toast.success("Trip Created Successfully 🚚");

  } catch (error) {
    toast.error(error.message || "Something went wrong");
  } finally {
    setIsLoading(false);
  }
};

  // ✅ VOICE INPUT (Browser Speech → Text)
  const startVoice = () => {
    if (!("webkitSpeechRecognition" in window)) {
      alert("Voice recognition not supported in this browser");
      return;
    }

    const recognition = new window.webkitSpeechRecognition();
    recognition.lang = "en-IN";
    recognition.continuous = false;
    recognition.interimResults = false;

    recognition.onstart = () => {
      setIsListening(true);
      console.log("Listening...");
    };

    recognition.onresult = (event) => {
      const voiceText = event.results[0][0].transcript;
      console.log("Voice Text:", voiceText);
      setQuestion(voiceText);

      // ✅ Auto create trip after voice
      setTimeout(() => {
        createTrip(voiceText);
      }, 1000);
    };

    recognition.onerror = (event) => {
      console.log("Voice error", event.error);
      alert("Voice recognition error");
      setIsListening(false);
    };

    recognition.onend = () => {
      setIsListening(false);
    };

    recognition.start();
  };

  // ✅ HANDLE ENTER KEY
  const handleKeyDown = (e) => {
    if (e.key === "Enter" && !isLoading) {
      createTrip();
    }
  };

  return (
    <div className="container">
      <h2>🚚 Supplier Dashboard</h2>

      <div className="trip-header">
        <div>
          <h3>Recent Trips</h3>
          <ToastContainer position="bottom-left" autoClose={5000} />
          <span className="trip-count">{trips.length} active trips</span>
        </div>
        <button
          className="schedule-btn"
          onClick={() => setShowSidebar(true)}
        >
          + Schedule New Trip
        </button>
      </div>

      <div className="table-container">
        <table className="trip-table">
          <thead>
            <tr>
              <th>Trip ID</th>
              <th>Vehicle & Driver</th>
              <th>Source → Destination</th>
              <th>Start Time</th>
              <th>Expected Arrival</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {trips.length === 0 ? (
              <tr>
                <td colSpan="6" className="no-data">
                  No trips scheduled yet. Create your first trip! 🎯
                </td>
              </tr>
            ) : (
              trips.map((trip, index) => (
                <tr key={trip.tripId || trip.id || index}>
                  <td>
                    <strong>#{trip.tripId || trip.id}</strong>
                  </td>
                  <td>
                    <div className="vehicle-info">
                      <span className="vehicle-number">
                        {trip.vehicleNumber}
                      </span>
                      <br />
                      <span className="driver-name">
                        {trip.driverName || trip.drivername}
                      </span>
                    </div>
                  </td>
                  <td>
                    <div className="route-info">
                      <span className="start-location">
                        {trip.startLocation}
                      </span>
                      <span className="arrow"> → </span>
                      <span className="destination">
                        {trip.destination}
                      </span>
                    </div>
                  </td>
                  <td>
                    {new Date(trip.startTime).toLocaleString("en-IN")}
                  </td>
                  <td>
                    {new Date(trip.expectedArrivalTime).toLocaleString("en-IN")}
                  </td>
                  <td>
                    <span
                      className={`status status-${trip.status
                        ?.toLowerCase()
                        .replace(" ", "-")}`}
                    >
                      {trip.status}
                    </span>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {/* Real-time indicator */}
      <div className="realtime-indicator">
        <span className="dot">●</span>
        Live updates every 10s • Last updated:{" "}
        {new Date().toLocaleTimeString("en-IN")}
      </div>

      {showSidebar && (
        <>
          <div
            className="sidebar-overlay"
            onClick={() => setShowSidebar(false)}
          />

          <div className={`sidebar ${showSidebar ? "active" : ""}`}>
            <div className="sidebar-header">
              <h3>📅 Schedule New Trip</h3>
              <button
                className="close-btn"
                onClick={() => setShowSidebar(false)}
              >
                ✕
              </button>
            </div>

            <div className="input-group">
              <input
                type="text"
                placeholder="e.g., Create trip from Hyderabad to Guntur today 5pm "
                value={question}
                onChange={(e) => setQuestion(e.target.value)}
                onKeyDown={handleKeyDown}
                className="search-input"
                disabled={isLoading}
              />

              <button
                onClick={startVoice}
                className={`voice-btn ${isListening ? "listening" : ""}`}
                disabled={isLoading}
              >
                {isListening ? "🎤 Listening..." : "🎤 Voice Input"}
              </button>

              <button
                onClick={createTrip}
                className="submit-btn"
                disabled={isLoading || !question.trim()}
              >
                {isLoading ? "Creating Trip..." : "🚀 Create Trip"}
              </button>
            </div>

            <div className="examples">
              <h4>💡 Examples:</h4>
              <div className="example-chips">
                <span>"Hyderabad to Vijayawada tomorrow 10am"</span>
                <span>"Guntur to Vizag Swift car urgent"</span>
                <span>"Bangalore pickup 3pm Innova"</span>
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  );
}

export default App;