// Gom các route của người bán. Mọi route /seller/* đều cần đăng nhập.
const express = require('express');
const { requireAuth } = require('../../middleware/auth');

const router = express.Router();
router.use('/seller', requireAuth);
router.use(require('./shop'));
router.use(require('./products'));
router.use(require('./vouchers'));
router.use(require('./orders'));
router.use(require('./stats'));

module.exports = router;
