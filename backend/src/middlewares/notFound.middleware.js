
const notFound = (req, res, next) => {
    const error = new Error("API endpoint not found");

    error.statusCode = 404;

    next(error);
};

module.exports = notFound;
