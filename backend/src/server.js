
require("dotenv").config();

const app = require("./app");
const { bootstrapAdmin } = require("./config/adminBootstrap");

const PORT = process.env.PORT || 3000;

const startServer = async () => {
    try {
        const adminResult = await bootstrapAdmin();

        if (adminResult.status === "created") {
            console.log("Admin account initialized successfully");
        } else if (adminResult.status === "existing") {
            console.log("Admin account already exists");
        } else if (adminResult.status === "skipped") {
            console.log("Admin bootstrap skipped:", adminResult.reason);
        }

        const server = app.listen(PORT, () => {
            console.log(`BarberUpdate Backend is running on port ${PORT}`);
            console.log(`Environment: ${process.env.NODE_ENV || "development"}`);
        });

        server.on("error", (error) => {
            console.error("Failed to start server:", error.message);
            process.exitCode = 1;
        });
    } catch (error) {
        console.error("Failed to initialize Backend:", error.message);
        process.exitCode = 1;
    }
};

startServer();
