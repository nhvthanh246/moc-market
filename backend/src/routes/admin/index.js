// Gom các route quản trị. Mọi route /admin/* cần đăng nhập với vai trò admin.
const express = require('express');
const { requireAuth, requireAdmin } = require('../../middleware/auth');

const router = express.Router();
router.use('/admin', requireAuth, requireAdmin);
router.use(require('./users'));
router.use(require('./shops'));
router.use(require('./categories'));
router.use(require('./vouchers'));
router.use(require('./carriers'));
router.use(require('./reports'));
router.use(require('./orders'));

module.exports = router;
