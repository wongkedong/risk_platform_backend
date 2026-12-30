-- Phase 3C Task 1: incremental slim MySQL DDL for performance vertical slice.
-- Source: docs/phase0/cebrisk.sql (cebrisk baseline). 10 tables required by Phase 3C.
-- Table names, columns, primary keys, indexes and charsets are preserved verbatim; no foreign keys.
SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS cebrisk DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE cebrisk;

-- ============================================================
-- Phase 3C: ptl_panel_info
-- ============================================================
CREATE TABLE IF NOT EXISTS `ptl_panel_info`  (
  `PANEL_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '面板ID',
  `PANEL_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '面板名称',
  `PARENT_PANEL_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '父面板ID',
  `DIS_ORDER` bigint NULL DEFAULT NULL COMMENT '显示顺序',
  `CONTENT` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '内容html格式',
  `PANEL_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT '01' COMMENT '面板类型（01：组合分析、02：全景分析、03：组合对比）',
  `PANEL_CLASSIFY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '面板分类（01：目录、02：报告）',
  `CREATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `PORT_TYPE` varchar(2) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '2' COMMENT '产品类型 1：单产品、2：多产品',
  `CONTENT_TYPE` varchar(2) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '02' COMMENT '产品内容分类 01 系统报告 02 我的报告 03 我的收藏',
  `IS_DEFAULT` int NULL DEFAULT 0 COMMENT '是否为默认（0 否 1是）',
  `RELATE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '收藏报告关联id',
  PRIMARY KEY (`PANEL_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '面板信息表' ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3C: ptl_report_his_info
-- ============================================================
CREATE TABLE IF NOT EXISTS `ptl_report_his_info`  (
  `REPORT_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '报告ID',
  `PANEL_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '模板ID',
  `REPORT_NAME` varchar(256) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '报告名称',
  `CONTENT` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '内容html格式',
  `CREATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `REMARK` varchar(256) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`REPORT_ID`, `PANEL_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_general_ci COMMENT = '报告历史记录表' ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3C: ptl_card_info
-- ============================================================
CREATE TABLE IF NOT EXISTS `ptl_card_info`  (
  `CARD_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '卡片ID',
  `CARD_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '卡片名称',
  `CARD_TYPE_1` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '卡片一级分类',
  `CARD_TYPE_2` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '卡片二级分类',
  `URL` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '卡片画面URL',
  `THUMBNAIL_URL` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '缩略图绝对路径',
  `WIDTH` bigint NULL DEFAULT NULL COMMENT '宽度(1-2之间)',
  `HEIGHT` bigint NULL DEFAULT NULL COMMENT '宽度整数任意',
  `CREATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `FILTER_DISPLAY_FIELD` bigint NULL DEFAULT 0 COMMENT '是否需要过滤显示字段',
  `FILTER_FIELD_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '过滤显示字段类型：指标类型代码',
  `CARD_TIPS` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '卡片提示信息',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CAN_SET_DISPLAY_FIELD` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT 'N',
  `CARD_DISPLAY_TYPE` char(10) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`CARD_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '报表卡片信息表' ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3C: ptl_card_comment_info
-- ============================================================
CREATE TABLE IF NOT EXISTS `ptl_card_comment_info`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '流水号',
  `REPORT_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '报告ID',
  `CARD_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '卡片ID',
  `CARD_PROP` varchar(256) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '卡片唯一序列号',
  `COMMENT` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '评论内容',
  `CREATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `REMARK` varchar(256) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_general_ci COMMENT = '卡片评论记录表' ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3C: ptl_current_card_form_cols
-- ============================================================
CREATE TABLE IF NOT EXISTS `ptl_current_card_form_cols`  (
  `CURRENT_CARD_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '卡片代码',
  `FORM_COLS` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '表单字段',
  `FORM_COLS_NAME` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '表单字段名称',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '类型：card，tab',
  PRIMARY KEY (`CURRENT_CARD_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '卡片表单显示顺序' ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3C: tm_chart_panel_collect
-- ============================================================
CREATE TABLE IF NOT EXISTS `tm_chart_panel_collect`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '32位UUID',
  `PANEL_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '面板ID',
  `COLLECT_ORDER` int NOT NULL DEFAULT 0 COMMENT '排序',
  `IS_DEFAULT` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否默认 Y是，N否',
  `TM_CREATETIME` timestamp NOT NULL COMMENT '创建时间',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人ID',
  `TM_ORGID` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'AUTO' COMMENT '所属机构ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_EFFECTFLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '有效标志',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '工作台面板收藏' ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3C: tm_custom_template
-- ============================================================
CREATE TABLE IF NOT EXISTS `tm_custom_template`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT 'ID',
  `TEMPLATE_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '模板名称',
  `TEMPLATE_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '模板类型',
  `TEMPLATE_PURPOSE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '模板用途',
  `TEMPLATE_STR` text CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL COMMENT '模板内容',
  `VERSION` bigint NOT NULL COMMENT '版本',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '创建人',
  `TM_CREATETIME` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '创建时间',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '更新人',
  `TM_UPDATETIME` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '自定义模板配置表' ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3C: user_scale_config
-- ============================================================
CREATE TABLE IF NOT EXISTS `user_scale_config`  (
  `ID` bigint NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `USER_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'default' COMMENT '用户ID，关联用户表',
  `CONFIG_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '配置名称（如\"企业规模分档\"）',
  `INTERVAL_TYPE` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '左开右闭' COMMENT '开闭类型：左开右闭, 左闭右开',
  `THRESHOLDS` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分档值，如 [\"100\"]',
  `BUCKETING_RESULT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分档结果映射，如 [\"≤100\",\">100\"]',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE,
  INDEX `idx_user_id`(`USER_ID` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 40 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '规模类型配置' ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3C: tm_campisi_mapping
-- ============================================================
CREATE TABLE IF NOT EXISTS `tm_campisi_mapping`  (
  `FC_TYPE` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '大类',
  `LEVEL1_MODULE_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '一级模块代码',
  `LEVEL2_SECTION_NAME` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '二级板块名称',
  `LEVEL2_MODULE_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '二级模块代码',
  `RATE_CLASS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '评级',
  `DECISION_RULES` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '判断规则',
  `YIELD_NAME` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '信用曲线名称',
  `YIELD_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '信用曲线代码',
  `NO_RISK_YIELD_NAME` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '无风险曲线名称',
  `NO_RISK_YIELD_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '无风险曲线ID（接财汇）',
  `LEVEL1_SECTION_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`DECISION_RULES`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'campisi映射表' ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3C: ptl_kind_conf_info
-- ============================================================
CREATE TABLE IF NOT EXISTS `ptl_kind_conf_info`  (
  `PROD_KIND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '产品分类ID',
  `PROD_KIND_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '产品分类名称',
  `INDEX_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '关联指数代码',
  `CONF_PARAMS` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '配置参数，写成json格式',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`PROD_KIND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '产品分类关联指数表' ROW_FORMAT = Dynamic;
