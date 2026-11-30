
const nodemailer = require("nodemailer");

const createEmailTransporter = () => {
    const smtpHost = process.env.SMTP_HOST;
    const smtpPort = Number(process.env.SMTP_PORT);
    const smtpUser = process.env.SMTP_USER;
    const smtpPass = process.env.SMTP_PASS;

    if (
        !smtpHost ||
        !Number.isInteger(smtpPort) ||
        smtpPort < 1 ||
        smtpPort > 65535 ||
        !smtpUser ||
        !smtpPass
    ) {
        throw new Error("SMTP configuration is missing or invalid");
    }

    const secure = smtpPort === 465;

    return nodemailer.createTransport({
        host: smtpHost,
        port: smtpPort,
        secure,
        requireTLS: !secure,
        auth: {
            user: smtpUser,
            pass: smtpPass
        },
        connectionTimeout: 15000,
        greetingTimeout: 10000,
        socketTimeout: 20000
    });
};

const sendPasswordResetOtp = async ({ to, otp }) => {
    if (
        typeof to !== "string" ||
        to.trim() === "" ||
        typeof otp !== "string" ||
        !/^[0-9]{6}$/.test(otp)
    ) {
        throw new Error("Invalid OTP email parameters");
    }

    const smtpFrom = process.env.SMTP_FROM;

    if (!smtpFrom) {
        throw new Error("SMTP_FROM is missing");
    }

    const transporter = createEmailTransporter();

    const mailOptions = {
        from: smtpFrom,
        to: to.trim(),
        subject: "BarberUpdate - Password Reset OTP",
        text: [
            "Hello,",
            "",
            "You have requested to reset your BarberUpdate password.",
            "",
            `Your verification code is: ${otp}`,
            "",
            "This code will expire in 5 minutes.",
            "",
            "If you did not request a password reset, please ignore this email.",
            "",
            "BarberUpdate Team"
        ].join("\n")
    };

    await transporter.sendMail(mailOptions);
};

const sendBarberAccountInvitation = async ({ to, fullName }) => {
    const email = typeof to === "string"
        ? to.trim()
        : "";

    if (
        email.length === 0 ||
        email.length > 255 ||
        !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)
    ) {
        throw new Error("Invalid barber invitation email address");
    }

    const name = typeof fullName === "string"
        ? fullName.trim()
        : "";

    const smtpFrom = process.env.SMTP_FROM;

    if (!smtpFrom) {
        throw new Error("SMTP_FROM is missing");
    }

    const transporter = createEmailTransporter();

    const mailOptions = {
        from: smtpFrom,
        to: email,
        subject: "BarberUpdate - Set Up Your Barber Account",
        text: [
            name ? `Hello ${name},` : "Hello,",
            "",
            "A BarberUpdate barber account has been created for you.",
            "",
            "To set your password:",
            "1. Open the BarberUpdate app and go to Login.",
            "2. Select Forgot Password.",
            "3. Enter the email address that received this message.",
            "4. Verify the OTP sent to your email.",
            "5. Set a new password and log in.",
            "",
            "Do not share your OTP or reset token with anyone.",
            "If you did not expect this account, contact your salon administrator.",
            "",
            "BarberUpdate Team"
        ].join("\n")
    };

    await transporter.sendMail(mailOptions);
};

module.exports = {
    sendPasswordResetOtp,
    sendBarberAccountInvitation
};
