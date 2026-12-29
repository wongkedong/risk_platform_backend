/*
 Navicat Premium Dump SQL

 Source Server         : 基线mysql
 Source Server Type    : MySQL
 Source Server Version : 80022 (8.0.22)
 Source Host           : 192.168.88.4:3306
 Source Schema         : cebrisk

 Target Server Type    : MySQL
 Target Server Version : 80022 (8.0.22)
 File Encoding         : 65001

 Date: 29/12/2026 17:06:02
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for act_app_appdef
-- ----------------------------
DROP TABLE IF EXISTS `act_app_appdef`;
CREATE TABLE `act_app_appdef`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `REV_` int NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `VERSION_` int NOT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_NAME_` varchar(4000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(4000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `ACT_IDX_APP_DEF_UNIQ`(`KEY_` ASC, `VERSION_` ASC, `TENANT_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_APP_DEF_DPLY`(`DEPLOYMENT_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_APP_DEF_DPLY` FOREIGN KEY (`DEPLOYMENT_ID_`) REFERENCES `act_app_deployment` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_app_databasechangelog
-- ----------------------------
DROP TABLE IF EXISTS `act_app_databasechangelog`;
CREATE TABLE `act_app_databasechangelog`  (
  `ID` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `AUTHOR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FILENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `DATEEXECUTED` datetime NOT NULL,
  `ORDEREXECUTED` int NOT NULL,
  `EXECTYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `MD5SUM` varchar(35) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COMMENTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TAG` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LIQUIBASE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTEXTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABELS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_app_databasechangeloglock
-- ----------------------------
DROP TABLE IF EXISTS `act_app_databasechangeloglock`;
CREATE TABLE `act_app_databasechangeloglock`  (
  `ID` int NOT NULL,
  `LOCKED` bit(1) NOT NULL,
  `LOCKGRANTED` datetime NULL DEFAULT NULL,
  `LOCKEDBY` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_app_deployment
-- ----------------------------
DROP TABLE IF EXISTS `act_app_deployment`;
CREATE TABLE `act_app_deployment`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOY_TIME_` datetime(3) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_app_deployment_resource
-- ----------------------------
DROP TABLE IF EXISTS `act_app_deployment_resource`;
CREATE TABLE `act_app_deployment_resource`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_BYTES_` longblob NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_APP_RSRC_DPL`(`DEPLOYMENT_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_APP_RSRC_DPL` FOREIGN KEY (`DEPLOYMENT_ID_`) REFERENCES `act_app_deployment` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_casedef
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_casedef`;
CREATE TABLE `act_cmmn_casedef`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `REV_` int NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `VERSION_` int NOT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_NAME_` varchar(4000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(4000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `HAS_GRAPHICAL_NOTATION_` bit(1) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  `DGRM_RESOURCE_NAME_` varchar(4000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `HAS_START_FORM_KEY_` bit(1) NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `ACT_IDX_CASE_DEF_UNIQ`(`KEY_` ASC, `VERSION_` ASC, `TENANT_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_CASE_DEF_DPLY`(`DEPLOYMENT_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_CASE_DEF_DPLY` FOREIGN KEY (`DEPLOYMENT_ID_`) REFERENCES `act_cmmn_deployment` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_databasechangelog
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_databasechangelog`;
CREATE TABLE `act_cmmn_databasechangelog`  (
  `ID` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `AUTHOR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FILENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `DATEEXECUTED` datetime NOT NULL,
  `ORDEREXECUTED` int NOT NULL,
  `EXECTYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `MD5SUM` varchar(35) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COMMENTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TAG` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LIQUIBASE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTEXTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABELS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_databasechangeloglock
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_databasechangeloglock`;
CREATE TABLE `act_cmmn_databasechangeloglock`  (
  `ID` int NOT NULL,
  `LOCKED` bit(1) NOT NULL,
  `LOCKGRANTED` datetime NULL DEFAULT NULL,
  `LOCKEDBY` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_deployment
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_deployment`;
CREATE TABLE `act_cmmn_deployment`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOY_TIME_` datetime(3) NULL DEFAULT NULL,
  `PARENT_DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_deployment_resource
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_deployment_resource`;
CREATE TABLE `act_cmmn_deployment_resource`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_BYTES_` longblob NULL,
  `GENERATED_` bit(1) NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_CMMN_RSRC_DPL`(`DEPLOYMENT_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_CMMN_RSRC_DPL` FOREIGN KEY (`DEPLOYMENT_ID_`) REFERENCES `act_cmmn_deployment` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_hi_case_inst
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_hi_case_inst`;
CREATE TABLE `act_cmmn_hi_case_inst`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `REV_` int NOT NULL,
  `BUSINESS_KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CASE_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `STATE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `START_TIME_` datetime(3) NULL DEFAULT NULL,
  `END_TIME_` datetime(3) NULL DEFAULT NULL,
  `START_USER_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CALLBACK_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CALLBACK_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  `REFERENCE_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `REFERENCE_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_hi_mil_inst
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_hi_mil_inst`;
CREATE TABLE `act_cmmn_hi_mil_inst`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `REV_` int NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TIME_STAMP_` datetime(3) NULL DEFAULT NULL,
  `CASE_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `CASE_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `ELEMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_hi_plan_item_inst
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_hi_plan_item_inst`;
CREATE TABLE `act_cmmn_hi_plan_item_inst`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `REV_` int NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `STATE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CASE_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CASE_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `STAGE_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `IS_STAGE_` bit(1) NULL DEFAULT NULL,
  `ELEMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ITEM_DEFINITION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ITEM_DEFINITION_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_AVAILABLE_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_ENABLED_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_DISABLED_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_STARTED_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_SUSPENDED_TIME_` datetime(3) NULL DEFAULT NULL,
  `COMPLETED_TIME_` datetime(3) NULL DEFAULT NULL,
  `OCCURRED_TIME_` datetime(3) NULL DEFAULT NULL,
  `TERMINATED_TIME_` datetime(3) NULL DEFAULT NULL,
  `EXIT_TIME_` datetime(3) NULL DEFAULT NULL,
  `ENDED_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_UPDATED_TIME_` datetime(3) NULL DEFAULT NULL,
  `START_USER_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `REFERENCE_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `REFERENCE_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  `ENTRY_CRITERION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `EXIT_CRITERION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SHOW_IN_OVERVIEW_` bit(1) NULL DEFAULT NULL,
  `EXTRA_VALUE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DERIVED_CASE_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_ru_case_inst
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_ru_case_inst`;
CREATE TABLE `act_cmmn_ru_case_inst`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `REV_` int NOT NULL,
  `BUSINESS_KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CASE_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `STATE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `START_TIME_` datetime(3) NULL DEFAULT NULL,
  `START_USER_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CALLBACK_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CALLBACK_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  `LOCK_TIME_` datetime(3) NULL DEFAULT NULL,
  `IS_COMPLETEABLE_` bit(1) NULL DEFAULT NULL,
  `REFERENCE_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `REFERENCE_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_CASE_INST_CASE_DEF`(`CASE_DEF_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_CASE_INST_PARENT`(`PARENT_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_CASE_INST_REF_ID_`(`REFERENCE_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_CASE_INST_CASE_DEF` FOREIGN KEY (`CASE_DEF_ID_`) REFERENCES `act_cmmn_casedef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_ru_mil_inst
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_ru_mil_inst`;
CREATE TABLE `act_cmmn_ru_mil_inst`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TIME_STAMP_` datetime(3) NULL DEFAULT NULL,
  `CASE_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `CASE_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `ELEMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_MIL_CASE_DEF`(`CASE_DEF_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_MIL_CASE_INST`(`CASE_INST_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_MIL_CASE_DEF` FOREIGN KEY (`CASE_DEF_ID_`) REFERENCES `act_cmmn_casedef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_MIL_CASE_INST` FOREIGN KEY (`CASE_INST_ID_`) REFERENCES `act_cmmn_ru_case_inst` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_ru_plan_item_inst
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_ru_plan_item_inst`;
CREATE TABLE `act_cmmn_ru_plan_item_inst`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `REV_` int NOT NULL,
  `CASE_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CASE_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `STAGE_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `IS_STAGE_` bit(1) NULL DEFAULT NULL,
  `ELEMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `STATE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_TIME_` datetime(3) NULL DEFAULT NULL,
  `START_USER_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `REFERENCE_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `REFERENCE_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '',
  `ITEM_DEFINITION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ITEM_DEFINITION_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `IS_COMPLETEABLE_` bit(1) NULL DEFAULT NULL,
  `IS_COUNT_ENABLED_` bit(1) NULL DEFAULT NULL,
  `VAR_COUNT_` int NULL DEFAULT NULL,
  `SENTRY_PART_INST_COUNT_` int NULL DEFAULT NULL,
  `LAST_AVAILABLE_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_ENABLED_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_DISABLED_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_STARTED_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_SUSPENDED_TIME_` datetime(3) NULL DEFAULT NULL,
  `COMPLETED_TIME_` datetime(3) NULL DEFAULT NULL,
  `OCCURRED_TIME_` datetime(3) NULL DEFAULT NULL,
  `TERMINATED_TIME_` datetime(3) NULL DEFAULT NULL,
  `EXIT_TIME_` datetime(3) NULL DEFAULT NULL,
  `ENDED_TIME_` datetime(3) NULL DEFAULT NULL,
  `ENTRY_CRITERION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `EXIT_CRITERION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `EXTRA_VALUE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DERIVED_CASE_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_PLAN_ITEM_CASE_DEF`(`CASE_DEF_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_PLAN_ITEM_CASE_INST`(`CASE_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_PLAN_ITEM_STAGE_INST`(`STAGE_INST_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_PLAN_ITEM_CASE_DEF` FOREIGN KEY (`CASE_DEF_ID_`) REFERENCES `act_cmmn_casedef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_PLAN_ITEM_CASE_INST` FOREIGN KEY (`CASE_INST_ID_`) REFERENCES `act_cmmn_ru_case_inst` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_cmmn_ru_sentry_part_inst
-- ----------------------------
DROP TABLE IF EXISTS `act_cmmn_ru_sentry_part_inst`;
CREATE TABLE `act_cmmn_ru_sentry_part_inst`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `REV_` int NOT NULL,
  `CASE_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CASE_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PLAN_ITEM_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ON_PART_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `IF_PART_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TIME_STAMP_` datetime(3) NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_SENTRY_CASE_DEF`(`CASE_DEF_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_SENTRY_CASE_INST`(`CASE_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_SENTRY_PLAN_ITEM`(`PLAN_ITEM_INST_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_SENTRY_CASE_DEF` FOREIGN KEY (`CASE_DEF_ID_`) REFERENCES `act_cmmn_casedef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_SENTRY_CASE_INST` FOREIGN KEY (`CASE_INST_ID_`) REFERENCES `act_cmmn_ru_case_inst` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_SENTRY_PLAN_ITEM` FOREIGN KEY (`PLAN_ITEM_INST_ID_`) REFERENCES `act_cmmn_ru_plan_item_inst` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_co_content_item
-- ----------------------------
DROP TABLE IF EXISTS `act_co_content_item`;
CREATE TABLE `act_co_content_item`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `MIME_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TASK_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTENT_STORE_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTENT_STORE_NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD_` varchar(400) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTENT_AVAILABLE_` bit(1) NULL DEFAULT b'0',
  `CREATED_` timestamp(6) NULL DEFAULT NULL,
  `CREATED_BY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LAST_MODIFIED_` timestamp(6) NULL DEFAULT NULL,
  `LAST_MODIFIED_BY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTENT_SIZE_` bigint NULL DEFAULT 0,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `idx_contitem_taskid`(`TASK_ID_` ASC) USING BTREE,
  INDEX `idx_contitem_procid`(`PROC_INST_ID_` ASC) USING BTREE,
  INDEX `idx_contitem_scope`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_co_databasechangelog
-- ----------------------------
DROP TABLE IF EXISTS `act_co_databasechangelog`;
CREATE TABLE `act_co_databasechangelog`  (
  `ID` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `AUTHOR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FILENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `DATEEXECUTED` datetime NOT NULL,
  `ORDEREXECUTED` int NOT NULL,
  `EXECTYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `MD5SUM` varchar(35) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COMMENTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TAG` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LIQUIBASE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTEXTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABELS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_co_databasechangeloglock
-- ----------------------------
DROP TABLE IF EXISTS `act_co_databasechangeloglock`;
CREATE TABLE `act_co_databasechangeloglock`  (
  `ID` int NOT NULL,
  `LOCKED` bit(1) NOT NULL,
  `LOCKGRANTED` datetime NULL DEFAULT NULL,
  `LOCKEDBY` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_dmn_databasechangelog
-- ----------------------------
DROP TABLE IF EXISTS `act_dmn_databasechangelog`;
CREATE TABLE `act_dmn_databasechangelog`  (
  `ID` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `AUTHOR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FILENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `DATEEXECUTED` datetime NOT NULL,
  `ORDEREXECUTED` int NOT NULL,
  `EXECTYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `MD5SUM` varchar(35) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COMMENTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TAG` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LIQUIBASE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTEXTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABELS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_dmn_databasechangeloglock
-- ----------------------------
DROP TABLE IF EXISTS `act_dmn_databasechangeloglock`;
CREATE TABLE `act_dmn_databasechangeloglock`  (
  `ID` int NOT NULL,
  `LOCKED` bit(1) NOT NULL,
  `LOCKGRANTED` datetime NULL DEFAULT NULL,
  `LOCKEDBY` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_dmn_decision_table
-- ----------------------------
DROP TABLE IF EXISTS `act_dmn_decision_table`;
CREATE TABLE `act_dmn_decision_table`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `VERSION_` int NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `ACT_IDX_DEC_TBL_UNIQ`(`KEY_` ASC, `VERSION_` ASC, `TENANT_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_dmn_deployment
-- ----------------------------
DROP TABLE IF EXISTS `act_dmn_deployment`;
CREATE TABLE `act_dmn_deployment`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOY_TIME_` datetime(3) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARENT_DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_dmn_deployment_resource
-- ----------------------------
DROP TABLE IF EXISTS `act_dmn_deployment_resource`;
CREATE TABLE `act_dmn_deployment_resource`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_BYTES_` longblob NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_dmn_hi_decision_execution
-- ----------------------------
DROP TABLE IF EXISTS `act_dmn_hi_decision_execution`;
CREATE TABLE `act_dmn_hi_decision_execution`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `DECISION_DEFINITION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `START_TIME_` datetime(3) NULL DEFAULT NULL,
  `END_TIME_` datetime(3) NULL DEFAULT NULL,
  `INSTANCE_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ACTIVITY_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FAILED_` bit(1) NULL DEFAULT b'0',
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `EXECUTION_JSON_` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_evt_log
-- ----------------------------
DROP TABLE IF EXISTS `act_evt_log`;
CREATE TABLE `act_evt_log`  (
  `LOG_NR_` bigint NOT NULL AUTO_INCREMENT,
  `TYPE_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TIME_STAMP_` timestamp(3) NOT NULL,
  `USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DATA_` longblob NULL,
  `LOCK_OWNER_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `LOCK_TIME_` timestamp(3) NULL DEFAULT NULL,
  `IS_PROCESSED_` tinyint NULL DEFAULT 0,
  PRIMARY KEY (`LOG_NR_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_fo_databasechangelog
-- ----------------------------
DROP TABLE IF EXISTS `act_fo_databasechangelog`;
CREATE TABLE `act_fo_databasechangelog`  (
  `ID` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `AUTHOR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FILENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `DATEEXECUTED` datetime NOT NULL,
  `ORDEREXECUTED` int NOT NULL,
  `EXECTYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `MD5SUM` varchar(35) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COMMENTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TAG` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LIQUIBASE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTEXTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABELS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_fo_databasechangeloglock
-- ----------------------------
DROP TABLE IF EXISTS `act_fo_databasechangeloglock`;
CREATE TABLE `act_fo_databasechangeloglock`  (
  `ID` int NOT NULL,
  `LOCKED` bit(1) NOT NULL,
  `LOCKGRANTED` datetime NULL DEFAULT NULL,
  `LOCKEDBY` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_fo_form_definition
-- ----------------------------
DROP TABLE IF EXISTS `act_fo_form_definition`;
CREATE TABLE `act_fo_form_definition`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `VERSION_` int NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `ACT_IDX_FORM_DEF_UNIQ`(`KEY_` ASC, `VERSION_` ASC, `TENANT_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_fo_form_deployment
-- ----------------------------
DROP TABLE IF EXISTS `act_fo_form_deployment`;
CREATE TABLE `act_fo_form_deployment`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOY_TIME_` datetime(3) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARENT_DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_fo_form_instance
-- ----------------------------
DROP TABLE IF EXISTS `act_fo_form_instance`;
CREATE TABLE `act_fo_form_instance`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FORM_DEFINITION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TASK_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUBMITTED_DATE_` datetime(3) NULL DEFAULT NULL,
  `SUBMITTED_BY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FORM_VALUES_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_fo_form_resource
-- ----------------------------
DROP TABLE IF EXISTS `act_fo_form_resource`;
CREATE TABLE `act_fo_form_resource`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_BYTES_` longblob NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ge_bytearray
-- ----------------------------
DROP TABLE IF EXISTS `act_ge_bytearray`;
CREATE TABLE `act_ge_bytearray`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `BYTES_` longblob NULL,
  `GENERATED_` tinyint NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_FK_BYTEARR_DEPL`(`DEPLOYMENT_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_BYTEARR_DEPL` FOREIGN KEY (`DEPLOYMENT_ID_`) REFERENCES `act_re_deployment` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ge_property
-- ----------------------------
DROP TABLE IF EXISTS `act_ge_property`;
CREATE TABLE `act_ge_property`  (
  `NAME_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `VALUE_` varchar(300) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REV_` int NULL DEFAULT NULL,
  PRIMARY KEY (`NAME_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_actinst
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_actinst`;
CREATE TABLE `act_hi_actinst`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT 1,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `ACT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CALL_PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ACT_NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ACT_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `ASSIGNEE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `START_TIME_` datetime(3) NOT NULL,
  `END_TIME_` datetime(3) NULL DEFAULT NULL,
  `DURATION_` bigint NULL DEFAULT NULL,
  `DELETE_REASON_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_HI_ACT_INST_START`(`START_TIME_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_ACT_INST_END`(`END_TIME_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_ACT_INST_PROCINST`(`PROC_INST_ID_` ASC, `ACT_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_ACT_INST_EXEC`(`EXECUTION_ID_` ASC, `ACT_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_attachment
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_attachment`;
CREATE TABLE `act_hi_attachment`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `URL_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CONTENT_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TIME_` datetime(3) NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_comment
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_comment`;
CREATE TABLE `act_hi_comment`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TIME_` datetime(3) NOT NULL,
  `USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ACTION_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `MESSAGE_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `FULL_MSG_` longblob NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_detail
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_detail`;
CREATE TABLE `act_hi_detail`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ACT_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `VAR_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REV_` int NULL DEFAULT NULL,
  `TIME_` datetime(3) NOT NULL,
  `BYTEARRAY_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DOUBLE_` double NULL DEFAULT NULL,
  `LONG_` bigint NULL DEFAULT NULL,
  `TEXT_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TEXT2_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_HI_DETAIL_PROC_INST`(`PROC_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_DETAIL_ACT_INST`(`ACT_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_DETAIL_TIME`(`TIME_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_DETAIL_NAME`(`NAME_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_DETAIL_TASK_ID`(`TASK_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_entitylink
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_entitylink`;
CREATE TABLE `act_hi_entitylink`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `LINK_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` datetime(3) NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REF_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REF_SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REF_SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HIERARCHY_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_HI_ENT_LNK_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC, `LINK_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_ENT_LNK_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC, `LINK_TYPE_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_identitylink
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_identitylink`;
CREATE TABLE `act_hi_identitylink`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `GROUP_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` datetime(3) NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_HI_IDENT_LNK_USER`(`USER_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_IDENT_LNK_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_IDENT_LNK_SUB_SCOPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_IDENT_LNK_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_IDENT_LNK_TASK`(`TASK_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_IDENT_LNK_PROCINST`(`PROC_INST_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_procinst
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_procinst`;
CREATE TABLE `act_hi_procinst`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT 1,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `BUSINESS_KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `START_TIME_` datetime(3) NOT NULL,
  `END_TIME_` datetime(3) NULL DEFAULT NULL,
  `DURATION_` bigint NULL DEFAULT NULL,
  `START_USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `START_ACT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `END_ACT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUPER_PROCESS_INSTANCE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DELETE_REASON_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CALLBACK_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CALLBACK_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REFERENCE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REFERENCE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `PROC_INST_ID_`(`PROC_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_PRO_INST_END`(`END_TIME_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_PRO_I_BUSKEY`(`BUSINESS_KEY_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_taskinst
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_taskinst`;
CREATE TABLE `act_hi_taskinst`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT 1,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_DEF_KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROPAGATED_STAGE_INST_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PARENT_TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `OWNER_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ASSIGNEE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `START_TIME_` datetime(3) NOT NULL,
  `CLAIM_TIME_` datetime(3) NULL DEFAULT NULL,
  `END_TIME_` datetime(3) NULL DEFAULT NULL,
  `DURATION_` bigint NULL DEFAULT NULL,
  `DELETE_REASON_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PRIORITY_` int NULL DEFAULT NULL,
  `DUE_DATE_` datetime(3) NULL DEFAULT NULL,
  `FORM_KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  `LAST_UPDATED_TIME_` datetime(3) NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_HI_TASK_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_TASK_SUB_SCOPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_TASK_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_TASK_INST_PROCINST`(`PROC_INST_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_tsk_log
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_tsk_log`;
CREATE TABLE `act_hi_tsk_log`  (
  `ID_` bigint NOT NULL AUTO_INCREMENT,
  `TYPE_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TIME_STAMP_` timestamp(3) NOT NULL,
  `USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DATA_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_hi_varinst
-- ----------------------------
DROP TABLE IF EXISTS `act_hi_varinst`;
CREATE TABLE `act_hi_varinst`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT 1,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `VAR_TYPE_` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `BYTEARRAY_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DOUBLE_` double NULL DEFAULT NULL,
  `LONG_` bigint NULL DEFAULT NULL,
  `TEXT_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TEXT2_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` datetime(3) NULL DEFAULT NULL,
  `LAST_UPDATED_TIME_` datetime(3) NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_HI_PROCVAR_NAME_TYPE`(`NAME_` ASC, `VAR_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_VAR_SCOPE_ID_TYPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_VAR_SUB_ID_TYPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_PROCVAR_PROC_INST`(`PROC_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_PROCVAR_TASK_ID`(`TASK_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_HI_PROCVAR_EXE`(`EXECUTION_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_id_bytearray
-- ----------------------------
DROP TABLE IF EXISTS `act_id_bytearray`;
CREATE TABLE `act_id_bytearray`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `BYTES_` longblob NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_id_group
-- ----------------------------
DROP TABLE IF EXISTS `act_id_group`;
CREATE TABLE `act_id_group`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_id_info
-- ----------------------------
DROP TABLE IF EXISTS `act_id_info`;
CREATE TABLE `act_id_info`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `USER_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TYPE_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `VALUE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PASSWORD_` longblob NULL,
  `PARENT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_id_membership
-- ----------------------------
DROP TABLE IF EXISTS `act_id_membership`;
CREATE TABLE `act_id_membership`  (
  `USER_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `GROUP_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  PRIMARY KEY (`USER_ID_`, `GROUP_ID_`) USING BTREE,
  INDEX `ACT_FK_MEMB_GROUP`(`GROUP_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_MEMB_GROUP` FOREIGN KEY (`GROUP_ID_`) REFERENCES `act_id_group` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_MEMB_USER` FOREIGN KEY (`USER_ID_`) REFERENCES `act_id_user` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_id_priv
-- ----------------------------
DROP TABLE IF EXISTS `act_id_priv`;
CREATE TABLE `act_id_priv`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `ACT_UNIQ_PRIV_NAME`(`NAME_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_id_priv_mapping
-- ----------------------------
DROP TABLE IF EXISTS `act_id_priv_mapping`;
CREATE TABLE `act_id_priv_mapping`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `PRIV_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `GROUP_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_FK_PRIV_MAPPING`(`PRIV_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_PRIV_USER`(`USER_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_PRIV_GROUP`(`GROUP_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_PRIV_MAPPING` FOREIGN KEY (`PRIV_ID_`) REFERENCES `act_id_priv` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_id_property
-- ----------------------------
DROP TABLE IF EXISTS `act_id_property`;
CREATE TABLE `act_id_property`  (
  `NAME_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `VALUE_` varchar(300) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REV_` int NULL DEFAULT NULL,
  PRIMARY KEY (`NAME_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_id_token
-- ----------------------------
DROP TABLE IF EXISTS `act_id_token`;
CREATE TABLE `act_id_token`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `TOKEN_VALUE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TOKEN_DATE_` timestamp(3) NULL DEFAULT NULL,
  `IP_ADDRESS_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `USER_AGENT_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TOKEN_DATA_` varchar(2000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_id_user
-- ----------------------------
DROP TABLE IF EXISTS `act_id_user`;
CREATE TABLE `act_id_user`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `FIRST_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `LAST_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DISPLAY_NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EMAIL_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PWD_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PICTURE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_procdef_info
-- ----------------------------
DROP TABLE IF EXISTS `act_procdef_info`;
CREATE TABLE `act_procdef_info`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `INFO_JSON_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `ACT_UNIQ_INFO_PROCDEF`(`PROC_DEF_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_INFO_PROCDEF`(`PROC_DEF_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_INFO_JSON_BA`(`INFO_JSON_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_INFO_JSON_BA` FOREIGN KEY (`INFO_JSON_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_INFO_PROCDEF` FOREIGN KEY (`PROC_DEF_ID_`) REFERENCES `act_re_procdef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_re_deployment
-- ----------------------------
DROP TABLE IF EXISTS `act_re_deployment`;
CREATE TABLE `act_re_deployment`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  `DEPLOY_TIME_` timestamp(3) NULL DEFAULT NULL,
  `DERIVED_FROM_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DERIVED_FROM_ROOT_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PARENT_DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ENGINE_VERSION_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_re_model
-- ----------------------------
DROP TABLE IF EXISTS `act_re_model`;
CREATE TABLE `act_re_model`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` timestamp(3) NULL DEFAULT NULL,
  `LAST_UPDATE_TIME_` timestamp(3) NULL DEFAULT NULL,
  `VERSION_` int NULL DEFAULT NULL,
  `META_INFO_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EDITOR_SOURCE_VALUE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EDITOR_SOURCE_EXTRA_VALUE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_FK_MODEL_SOURCE`(`EDITOR_SOURCE_VALUE_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_MODEL_SOURCE_EXTRA`(`EDITOR_SOURCE_EXTRA_VALUE_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_MODEL_DEPLOYMENT`(`DEPLOYMENT_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_MODEL_DEPLOYMENT` FOREIGN KEY (`DEPLOYMENT_ID_`) REFERENCES `act_re_deployment` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_MODEL_SOURCE` FOREIGN KEY (`EDITOR_SOURCE_VALUE_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_MODEL_SOURCE_EXTRA` FOREIGN KEY (`EDITOR_SOURCE_EXTRA_VALUE_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_re_procdef
-- ----------------------------
DROP TABLE IF EXISTS `act_re_procdef`;
CREATE TABLE `act_re_procdef`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `VERSION_` int NOT NULL,
  `DEPLOYMENT_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `RESOURCE_NAME_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DGRM_RESOURCE_NAME_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HAS_START_FORM_KEY_` tinyint NULL DEFAULT NULL,
  `HAS_GRAPHICAL_NOTATION_` tinyint NULL DEFAULT NULL,
  `SUSPENSION_STATE_` int NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  `ENGINE_VERSION_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DERIVED_FROM_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DERIVED_FROM_ROOT_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DERIVED_VERSION_` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `ACT_UNIQ_PROCDEF`(`KEY_` ASC, `VERSION_` ASC, `DERIVED_VERSION_` ASC, `TENANT_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_actinst
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_actinst`;
CREATE TABLE `act_ru_actinst`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT 1,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `ACT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CALL_PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ACT_NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ACT_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `ASSIGNEE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `START_TIME_` datetime(3) NOT NULL,
  `END_TIME_` datetime(3) NULL DEFAULT NULL,
  `DURATION_` bigint NULL DEFAULT NULL,
  `DELETE_REASON_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_RU_ACTI_START`(`START_TIME_` ASC) USING BTREE,
  INDEX `ACT_IDX_RU_ACTI_END`(`END_TIME_` ASC) USING BTREE,
  INDEX `ACT_IDX_RU_ACTI_PROC`(`PROC_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_RU_ACTI_PROC_ACT`(`PROC_INST_ID_` ASC, `ACT_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_RU_ACTI_EXEC`(`EXECUTION_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_RU_ACTI_EXEC_ACT`(`EXECUTION_ID_` ASC, `ACT_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_deadletter_job
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_deadletter_job`;
CREATE TABLE `act_ru_deadletter_job`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `EXCLUSIVE_` tinyint(1) NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROCESS_INSTANCE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ELEMENT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ELEMENT_NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXCEPTION_STACK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXCEPTION_MSG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DUEDATE_` timestamp(3) NULL DEFAULT NULL,
  `REPEAT_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_CFG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CUSTOM_VALUES_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` timestamp(3) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_DEADLETTER_JOB_EXCEPTION_STACK_ID`(`EXCEPTION_STACK_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_DEADLETTER_JOB_CUSTOM_VALUES_ID`(`CUSTOM_VALUES_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_DJOB_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_DJOB_SUB_SCOPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_DJOB_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_FK_DEADLETTER_JOB_EXECUTION`(`EXECUTION_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_DEADLETTER_JOB_PROCESS_INSTANCE`(`PROCESS_INSTANCE_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_DEADLETTER_JOB_PROC_DEF`(`PROC_DEF_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_DEADLETTER_JOB_CUSTOM_VALUES` FOREIGN KEY (`CUSTOM_VALUES_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_DEADLETTER_JOB_EXCEPTION` FOREIGN KEY (`EXCEPTION_STACK_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_DEADLETTER_JOB_EXECUTION` FOREIGN KEY (`EXECUTION_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_DEADLETTER_JOB_PROC_DEF` FOREIGN KEY (`PROC_DEF_ID_`) REFERENCES `act_re_procdef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_DEADLETTER_JOB_PROCESS_INSTANCE` FOREIGN KEY (`PROCESS_INSTANCE_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_entitylink
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_entitylink`;
CREATE TABLE `act_ru_entitylink`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `CREATE_TIME_` datetime(3) NULL DEFAULT NULL,
  `LINK_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REF_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REF_SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REF_SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HIERARCHY_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_ENT_LNK_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC, `LINK_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_ENT_LNK_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC, `LINK_TYPE_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_event_subscr
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_event_subscr`;
CREATE TABLE `act_ru_event_subscr`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `EVENT_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `EVENT_NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ACTIVITY_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CONFIGURATION_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATED_` timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_EVENT_SUBSCR_CONFIG_`(`CONFIGURATION_` ASC) USING BTREE,
  INDEX `ACT_FK_EVENT_EXEC`(`EXECUTION_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_EVENT_EXEC` FOREIGN KEY (`EXECUTION_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_execution
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_execution`;
CREATE TABLE `act_ru_execution`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `BUSINESS_KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PARENT_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUPER_EXEC_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ROOT_PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ACT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `IS_ACTIVE_` tinyint NULL DEFAULT NULL,
  `IS_CONCURRENT_` tinyint NULL DEFAULT NULL,
  `IS_SCOPE_` tinyint NULL DEFAULT NULL,
  `IS_EVENT_SCOPE_` tinyint NULL DEFAULT NULL,
  `IS_MI_ROOT_` tinyint NULL DEFAULT NULL,
  `SUSPENSION_STATE_` int NULL DEFAULT NULL,
  `CACHED_ENT_STATE_` int NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `START_ACT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `START_TIME_` datetime(3) NULL DEFAULT NULL,
  `START_USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `LOCK_TIME_` timestamp(3) NULL DEFAULT NULL,
  `IS_COUNT_ENABLED_` tinyint NULL DEFAULT NULL,
  `EVT_SUBSCR_COUNT_` int NULL DEFAULT NULL,
  `TASK_COUNT_` int NULL DEFAULT NULL,
  `JOB_COUNT_` int NULL DEFAULT NULL,
  `TIMER_JOB_COUNT_` int NULL DEFAULT NULL,
  `SUSP_JOB_COUNT_` int NULL DEFAULT NULL,
  `DEADLETTER_JOB_COUNT_` int NULL DEFAULT NULL,
  `VAR_COUNT_` int NULL DEFAULT NULL,
  `ID_LINK_COUNT_` int NULL DEFAULT NULL,
  `CALLBACK_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CALLBACK_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REFERENCE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REFERENCE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROPAGATED_STAGE_INST_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_EXEC_BUSKEY`(`BUSINESS_KEY_` ASC) USING BTREE,
  INDEX `ACT_IDC_EXEC_ROOT`(`ROOT_PROC_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_EXE_PROCINST`(`PROC_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_EXE_PARENT`(`PARENT_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_EXE_SUPER`(`SUPER_EXEC_` ASC) USING BTREE,
  INDEX `ACT_FK_EXE_PROCDEF`(`PROC_DEF_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_EXE_PARENT` FOREIGN KEY (`PARENT_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_EXE_PROCDEF` FOREIGN KEY (`PROC_DEF_ID_`) REFERENCES `act_re_procdef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_EXE_PROCINST` FOREIGN KEY (`PROC_INST_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `ACT_FK_EXE_SUPER` FOREIGN KEY (`SUPER_EXEC_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_history_job
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_history_job`;
CREATE TABLE `act_ru_history_job`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `LOCK_EXP_TIME_` timestamp(3) NULL DEFAULT NULL,
  `LOCK_OWNER_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `RETRIES_` int NULL DEFAULT NULL,
  `EXCEPTION_STACK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXCEPTION_MSG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_CFG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CUSTOM_VALUES_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ADV_HANDLER_CFG_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` timestamp(3) NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_identitylink
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_identitylink`;
CREATE TABLE `act_ru_identitylink`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `GROUP_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `USER_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_IDENT_LNK_USER`(`USER_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_IDENT_LNK_GROUP`(`GROUP_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_IDENT_LNK_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_IDENT_LNK_SUB_SCOPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_IDENT_LNK_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_ATHRZ_PROCEDEF`(`PROC_DEF_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_TSKASS_TASK`(`TASK_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_IDL_PROCINST`(`PROC_INST_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_ATHRZ_PROCEDEF` FOREIGN KEY (`PROC_DEF_ID_`) REFERENCES `act_re_procdef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_IDL_PROCINST` FOREIGN KEY (`PROC_INST_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_TSKASS_TASK` FOREIGN KEY (`TASK_ID_`) REFERENCES `act_ru_task` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_job
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_job`;
CREATE TABLE `act_ru_job`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `LOCK_EXP_TIME_` timestamp(3) NULL DEFAULT NULL,
  `LOCK_OWNER_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXCLUSIVE_` tinyint(1) NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROCESS_INSTANCE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ELEMENT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ELEMENT_NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `RETRIES_` int NULL DEFAULT NULL,
  `EXCEPTION_STACK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXCEPTION_MSG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DUEDATE_` timestamp(3) NULL DEFAULT NULL,
  `REPEAT_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_CFG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CUSTOM_VALUES_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` timestamp(3) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_JOB_EXCEPTION_STACK_ID`(`EXCEPTION_STACK_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_JOB_CUSTOM_VALUES_ID`(`CUSTOM_VALUES_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_JOB_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_JOB_SUB_SCOPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_JOB_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_FK_JOB_EXECUTION`(`EXECUTION_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_JOB_PROCESS_INSTANCE`(`PROCESS_INSTANCE_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_JOB_PROC_DEF`(`PROC_DEF_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_JOB_CUSTOM_VALUES` FOREIGN KEY (`CUSTOM_VALUES_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_JOB_EXCEPTION` FOREIGN KEY (`EXCEPTION_STACK_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_JOB_EXECUTION` FOREIGN KEY (`EXECUTION_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_JOB_PROC_DEF` FOREIGN KEY (`PROC_DEF_ID_`) REFERENCES `act_re_procdef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_JOB_PROCESS_INSTANCE` FOREIGN KEY (`PROCESS_INSTANCE_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_suspended_job
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_suspended_job`;
CREATE TABLE `act_ru_suspended_job`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `EXCLUSIVE_` tinyint(1) NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROCESS_INSTANCE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ELEMENT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ELEMENT_NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `RETRIES_` int NULL DEFAULT NULL,
  `EXCEPTION_STACK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXCEPTION_MSG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DUEDATE_` timestamp(3) NULL DEFAULT NULL,
  `REPEAT_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_CFG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CUSTOM_VALUES_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` timestamp(3) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_SUSPENDED_JOB_EXCEPTION_STACK_ID`(`EXCEPTION_STACK_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_SUSPENDED_JOB_CUSTOM_VALUES_ID`(`CUSTOM_VALUES_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_SJOB_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_SJOB_SUB_SCOPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_SJOB_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_FK_SUSPENDED_JOB_EXECUTION`(`EXECUTION_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_SUSPENDED_JOB_PROCESS_INSTANCE`(`PROCESS_INSTANCE_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_SUSPENDED_JOB_PROC_DEF`(`PROC_DEF_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_SUSPENDED_JOB_CUSTOM_VALUES` FOREIGN KEY (`CUSTOM_VALUES_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_SUSPENDED_JOB_EXCEPTION` FOREIGN KEY (`EXCEPTION_STACK_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_SUSPENDED_JOB_EXECUTION` FOREIGN KEY (`EXECUTION_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_SUSPENDED_JOB_PROC_DEF` FOREIGN KEY (`PROC_DEF_ID_`) REFERENCES `act_re_procdef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_SUSPENDED_JOB_PROCESS_INSTANCE` FOREIGN KEY (`PROCESS_INSTANCE_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_task
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_task`;
CREATE TABLE `act_ru_task`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROPAGATED_STAGE_INST_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PARENT_TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_DEF_KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `OWNER_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ASSIGNEE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DELEGATION_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PRIORITY_` int NULL DEFAULT NULL,
  `CREATE_TIME_` timestamp(3) NULL DEFAULT NULL,
  `DUE_DATE_` datetime(3) NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUSPENSION_STATE_` int NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  `FORM_KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CLAIM_TIME_` datetime(3) NULL DEFAULT NULL,
  `IS_COUNT_ENABLED_` tinyint NULL DEFAULT NULL,
  `VAR_COUNT_` int NULL DEFAULT NULL,
  `ID_LINK_COUNT_` int NULL DEFAULT NULL,
  `SUB_TASK_COUNT_` int NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_TASK_CREATE`(`CREATE_TIME_` ASC) USING BTREE,
  INDEX `ACT_IDX_TASK_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_TASK_SUB_SCOPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_TASK_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_FK_TASK_EXE`(`EXECUTION_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_TASK_PROCINST`(`PROC_INST_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_TASK_PROCDEF`(`PROC_DEF_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_TASK_EXE` FOREIGN KEY (`EXECUTION_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_TASK_PROCDEF` FOREIGN KEY (`PROC_DEF_ID_`) REFERENCES `act_re_procdef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_TASK_PROCINST` FOREIGN KEY (`PROC_INST_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_timer_job
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_timer_job`;
CREATE TABLE `act_ru_timer_job`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `LOCK_EXP_TIME_` timestamp(3) NULL DEFAULT NULL,
  `LOCK_OWNER_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXCLUSIVE_` tinyint(1) NULL DEFAULT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROCESS_INSTANCE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_DEF_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ELEMENT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ELEMENT_NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_DEFINITION_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `RETRIES_` int NULL DEFAULT NULL,
  `EXCEPTION_STACK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `EXCEPTION_MSG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DUEDATE_` timestamp(3) NULL DEFAULT NULL,
  `REPEAT_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `HANDLER_CFG_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CUSTOM_VALUES_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` timestamp(3) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_TIMER_JOB_EXCEPTION_STACK_ID`(`EXCEPTION_STACK_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_TIMER_JOB_CUSTOM_VALUES_ID`(`CUSTOM_VALUES_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_TJOB_SCOPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_TJOB_SUB_SCOPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_TJOB_SCOPE_DEF`(`SCOPE_DEFINITION_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_FK_TIMER_JOB_EXECUTION`(`EXECUTION_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_TIMER_JOB_PROCESS_INSTANCE`(`PROCESS_INSTANCE_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_TIMER_JOB_PROC_DEF`(`PROC_DEF_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_TIMER_JOB_CUSTOM_VALUES` FOREIGN KEY (`CUSTOM_VALUES_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_TIMER_JOB_EXCEPTION` FOREIGN KEY (`EXCEPTION_STACK_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_TIMER_JOB_EXECUTION` FOREIGN KEY (`EXECUTION_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_TIMER_JOB_PROC_DEF` FOREIGN KEY (`PROC_DEF_ID_`) REFERENCES `act_re_procdef` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_TIMER_JOB_PROCESS_INSTANCE` FOREIGN KEY (`PROCESS_INSTANCE_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for act_ru_variable
-- ----------------------------
DROP TABLE IF EXISTS `act_ru_variable`;
CREATE TABLE `act_ru_variable`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `EXECUTION_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PROC_INST_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TASK_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `BYTEARRAY_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `DOUBLE_` double NULL DEFAULT NULL,
  `LONG_` bigint NULL DEFAULT NULL,
  `TEXT_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TEXT2_` varchar(4000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `ACT_IDX_RU_VAR_SCOPE_ID_TYPE`(`SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_IDX_RU_VAR_SUB_ID_TYPE`(`SUB_SCOPE_ID_` ASC, `SCOPE_TYPE_` ASC) USING BTREE,
  INDEX `ACT_FK_VAR_BYTEARRAY`(`BYTEARRAY_ID_` ASC) USING BTREE,
  INDEX `ACT_IDX_VARIABLE_TASK_ID`(`TASK_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_VAR_EXE`(`EXECUTION_ID_` ASC) USING BTREE,
  INDEX `ACT_FK_VAR_PROCINST`(`PROC_INST_ID_` ASC) USING BTREE,
  CONSTRAINT `ACT_FK_VAR_BYTEARRAY` FOREIGN KEY (`BYTEARRAY_ID_`) REFERENCES `act_ge_bytearray` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_VAR_EXE` FOREIGN KEY (`EXECUTION_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ACT_FK_VAR_PROCINST` FOREIGN KEY (`PROC_INST_ID_`) REFERENCES `act_ru_execution` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_adapter
-- ----------------------------
DROP TABLE IF EXISTS `adpt_adapter`;
CREATE TABLE `adpt_adapter`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `ADAPTERSQL` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '适配器SQL',
  `BASICDATASETID` decimal(10, 0) NULL DEFAULT NULL COMMENT '基础数据集ID',
  `NAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '名称',
  `UNIONDATASETID` decimal(10, 0) NULL DEFAULT NULL COMMENT '联合数据集ID',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 12 CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '分布式适配器基础定义' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_adaptercolconfig
-- ----------------------------
DROP TABLE IF EXISTS `adpt_adaptercolconfig`;
CREATE TABLE `adpt_adaptercolconfig`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CHARFROM` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '字符开始',
  `CHARTO` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '字符结束',
  `COLENDNO` decimal(10, 0) NULL DEFAULT NULL COMMENT '结束列',
  `COLNO` decimal(10, 0) NULL DEFAULT NULL COMMENT '列数',
  `COLSTARTNO` decimal(10, 0) NULL DEFAULT NULL COMMENT '开始列',
  `COLTYPE` decimal(10, 0) NULL DEFAULT NULL COMMENT '字段类型',
  `COLNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '字段名',
  `DATASETID` decimal(10, 0) NULL DEFAULT NULL COMMENT '数据集id',
  `FILTERFIELDVALUE` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '过滤值',
  `FILTERFUNCCLASS` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '过滤第三方类',
  `FILTERTYPE` decimal(10, 0) NULL DEFAULT NULL COMMENT '过滤器类型',
  `FUNCCLASS` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '增强第三方类',
  `FUNCPARAMS` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '增强参数',
  `ORDERNUM` decimal(10, 0) NULL DEFAULT NULL COMMENT '序列',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '分布式适配器列配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_adaptermsgcolmap
-- ----------------------------
DROP TABLE IF EXISTS `adpt_adaptermsgcolmap`;
CREATE TABLE `adpt_adaptermsgcolmap`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `ADACOLCONFIGID` decimal(10, 0) NULL DEFAULT NULL COMMENT '列配置id',
  `ADAPTERID` decimal(10, 0) NULL DEFAULT NULL COMMENT '适配器id',
  `MSGCOL` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '消息列',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '分布式适配器列匹配表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_adapteruniquerun
-- ----------------------------
DROP TABLE IF EXISTS `adpt_adapteruniquerun`;
CREATE TABLE `adpt_adapteruniquerun`  (
  `ADAPTERID` decimal(10, 0) NOT NULL COMMENT '适配器id',
  `OPMACHINENAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '适配器运行机器物理地址',
  `STARTTIME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '开始时间',
  PRIMARY KEY (`ADAPTERID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '适配器运行唯一判定表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_basicdataset
-- ----------------------------
DROP TABLE IF EXISTS `adpt_basicdataset`;
CREATE TABLE `adpt_basicdataset`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `BASICDATASQL` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '基础数据集sql',
  `DATASOURCEID` decimal(10, 0) NULL DEFAULT NULL COMMENT '数据源id',
  `NAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '名称',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '分布式适配器基础数据集表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_datasetcoltemp
-- ----------------------------
DROP TABLE IF EXISTS `adpt_datasetcoltemp`;
CREATE TABLE `adpt_datasetcoltemp`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `COLTYPE` decimal(10, 0) NULL DEFAULT NULL COMMENT '列类型',
  `COLNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '列名称',
  `DATASETID` decimal(10, 0) NULL DEFAULT NULL COMMENT '数据集id',
  `FUNCCLASS` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '第三方类',
  `FUNCPARAMS` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '第三方类参数',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '分布式适配器基础数据集临时表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_datasource
-- ----------------------------
DROP TABLE IF EXISTS `adpt_datasource`;
CREATE TABLE `adpt_datasource`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CONNDESC` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据源描述',
  `CONNNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '名称',
  `CONNTYPE` decimal(10, 0) NULL DEFAULT NULL COMMENT '数据库类型',
  `DBNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '名称',
  `HOSTADDRESS` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '连接地址',
  `USERNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '用户名',
  `USERPASSWORD` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '密码',
  `HOSTPORT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '0' COMMENT '端口号',
  `ACTIVE_FLAG` decimal(1, 0) NULL DEFAULT 1 COMMENT '是否激活',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 19 CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '适配器数据源配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_expfile_seq
-- ----------------------------
DROP TABLE IF EXISTS `adpt_expfile_seq`;
CREATE TABLE `adpt_expfile_seq`  (
  `SOURCEID` decimal(10, 0) NOT NULL COMMENT '适配器编号',
  `LATESTNUM` decimal(14, 0) NOT NULL COMMENT '最新的值',
  `STARTNUM` decimal(10, 0) NULL DEFAULT NULL COMMENT '开始值',
  `MAXNUM` decimal(14, 0) NULL DEFAULT NULL COMMENT '最大值',
  `ROLLTYPE` varchar(3) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '规则类型',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  PRIMARY KEY (`SOURCEID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '适配器导出文件自定义序列' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_filebackuprecord
-- ----------------------------
DROP TABLE IF EXISTS `adpt_filebackuprecord`;
CREATE TABLE `adpt_filebackuprecord`  (
  `ID` int NOT NULL AUTO_INCREMENT COMMENT '唯一主键',
  `SOURCEID` decimal(10, 0) NULL DEFAULT NULL COMMENT '适配器id',
  `ACTIONTIME` datetime NULL DEFAULT NULL COMMENT '执行时间',
  `FROMFILEPATH` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '文件原地址',
  `TOFILEPATH` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '目标文件地址',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3045 CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '文件备份日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_his_cfg
-- ----------------------------
DROP TABLE IF EXISTS `adpt_his_cfg`;
CREATE TABLE `adpt_his_cfg`  (
  `HIS_ID` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `ID` int NOT NULL,
  `CHARFROM` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CHARTO` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COLENDNO` decimal(10, 0) NULL DEFAULT NULL,
  `COLNO` decimal(10, 0) NULL DEFAULT NULL,
  `COLSTARTNO` decimal(10, 0) NULL DEFAULT NULL,
  `COLTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `COLNAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILTERFIELDVALUE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILTERFUNCCLASS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILTERTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `FUNCCLASS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FUNCPARAMS` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ORDERNUM` decimal(10, 0) NULL DEFAULT NULL,
  `INTERFACESOURCEID` decimal(10, 0) NULL DEFAULT NULL,
  `CREATE_TIME` datetime NULL DEFAULT NULL,
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `UPDATE_TIME` datetime NULL DEFAULT NULL,
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`HIS_ID`, `ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_his_map
-- ----------------------------
DROP TABLE IF EXISTS `adpt_his_map`;
CREATE TABLE `adpt_his_map`  (
  `HIS_ID` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `ID` int NOT NULL,
  `MSGCOL` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COLCONFIGID` decimal(10, 0) NULL DEFAULT NULL,
  `INTERFACEID` decimal(10, 0) NULL DEFAULT NULL,
  `CREATE_TIME` datetime NULL DEFAULT NULL,
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `UPDATE_TIME` datetime NULL DEFAULT NULL,
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`HIS_ID`, `ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_his_source
-- ----------------------------
DROP TABLE IF EXISTS `adpt_his_source`;
CREATE TABLE `adpt_his_source`  (
  `HIS_ID` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '历史标识符',
  `SOURCEID` int NOT NULL COMMENT 'ETL编号',
  `ACTIVESTATUS` decimal(1, 0) NULL DEFAULT 1,
  `AUTONDAYS` decimal(10, 0) NULL DEFAULT NULL,
  `AUTOTIME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `AUTOTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `BACKUPPATH` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CHANNELACCOUNT` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CHANNELPWD` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CHANNELTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `DBSQL` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `DEPNODATAGOFLAG` decimal(1, 0) NULL DEFAULT NULL,
  `DEPENDENCY` decimal(10, 0) NULL DEFAULT 0,
  `ENCODETYPE` decimal(10, 0) NULL DEFAULT NULL,
  `EXPSOURCECLASS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILETYPE` decimal(10, 0) NULL DEFAULT NULL,
  `FILEPATH` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `MSG` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `SOURCEDESC` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SOURCENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SOURCETYPE` decimal(10, 0) NULL DEFAULT NULL,
  `STARTDATE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `STARTTIME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TABLEENDCHAR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TABLESPILITCHAR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TABLESTARTLINE` decimal(10, 0) NULL DEFAULT NULL,
  `TABLENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TARGEDBTABLE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TRANTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `HOLIDAY` varchar(6) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `OUTFILEPATH` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `OUTFILENAME` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `OUTFILETYPE` decimal(3, 0) NULL DEFAULT 0,
  `OUTFILEENCODETYPE` decimal(3, 0) NULL DEFAULT 0,
  `AFTERCALLCLASS` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0',
  `PROJECTGROUP` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `WRITESPILITCHAR` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_TIME` datetime NULL DEFAULT NULL,
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `UPDATE_TIME` datetime NULL DEFAULT NULL,
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SOURCESECTYPE` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CUSTOM_BEFORE_EXECUTE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CUSTOM_AFTER_EXECUTE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `END_CHAR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ORDER_NUM` int NULL DEFAULT 0,
  `TARGET_DBSOURCE` int NULL DEFAULT 0,
  `DBSOURCE` int NULL DEFAULT 0 COMMENT '上游数据源',
  `NEW_LINE_CHAR` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '换行符',
  `SRC_DB_TABLES` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'SQL的源表',
  `autoflag` tinyint(1) NULL DEFAULT 0,
  `backupflag` tinyint(1) NULL DEFAULT 0,
  `batchexeflag` tinyint(1) NULL DEFAULT 0,
  `outfiletitleflag` tinyint(1) NULL DEFAULT 0,
  `outnodatagenfileflag` tinyint(1) NULL DEFAULT 0,
  `localfileflag` tinyint(1) NULL DEFAULT 0,
  `fileMultiFlag` tinyint(1) NULL DEFAULT 0,
  `OK_CHECK_FLAG` tinyint(1) NULL DEFAULT 0 COMMENT '是否等待标识文件',
  `OK_CHARS` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标识符(.OK)',
  `OK_WAIT_TIME` int NULL DEFAULT 0 COMMENT '标识等待时间(秒)',
  `TRC_TARGET_TB_FLAG` tinyint(1) NULL DEFAULT 0 COMMENT '是否清空目标表',
  PRIMARY KEY (`HIS_ID`, `SOURCEID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_interfacecolconfig
-- ----------------------------
DROP TABLE IF EXISTS `adpt_interfacecolconfig`;
CREATE TABLE `adpt_interfacecolconfig`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CHARFROM` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CHARTO` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COLENDNO` decimal(10, 0) NULL DEFAULT NULL,
  `COLNO` decimal(10, 0) NULL DEFAULT NULL,
  `COLSTARTNO` decimal(10, 0) NULL DEFAULT NULL,
  `COLTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `COLNAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILTERFIELDVALUE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILTERFUNCCLASS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILTERTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `FUNCCLASS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FUNCPARAMS` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ORDERNUM` decimal(10, 0) NULL DEFAULT NULL,
  `INTERFACESOURCEID` decimal(10, 0) NULL DEFAULT NULL,
  `CREATE_TIME` datetime NULL DEFAULT NULL,
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `UPDATE_TIME` datetime NULL DEFAULT NULL,
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2112281820 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_interfacelog
-- ----------------------------
DROP TABLE IF EXISTS `adpt_interfacelog`;
CREATE TABLE `adpt_interfacelog`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CURSTATUS` decimal(10, 0) NULL DEFAULT NULL COMMENT '状态',
  `DELRECORDS` decimal(10, 0) NULL DEFAULT NULL COMMENT '删除数量',
  `ENDTIME` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `ERRORMSG` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '错误消息',
  `EXEUSER` decimal(10, 0) NULL DEFAULT NULL COMMENT '执行人',
  `FAILEDNUM` decimal(10, 0) NULL DEFAULT NULL COMMENT '失败数量',
  `SOURCEID` decimal(10, 0) NULL DEFAULT NULL COMMENT '适配器id',
  `STARTTIME` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `SUCCESSNUM` decimal(10, 0) NULL DEFAULT NULL COMMENT '成功数量',
  `OUTPARAMS` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '适配器执行外部参数',
  `RECORDINFO` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '适配器执行记录信息',
  `INSTANCE_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '每次运行实例唯一编号',
  `resultFlag` tinyint(1) NULL DEFAULT 0,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 978648 CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_interfacemsgcolmap
-- ----------------------------
DROP TABLE IF EXISTS `adpt_interfacemsgcolmap`;
CREATE TABLE `adpt_interfacemsgcolmap`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `MSGCOL` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COLCONFIGID` decimal(10, 0) NULL DEFAULT NULL,
  `INTERFACEID` decimal(10, 0) NULL DEFAULT NULL,
  `CREATE_TIME` datetime NULL DEFAULT NULL,
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `UPDATE_TIME` datetime NULL DEFAULT NULL,
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2112281825 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_interfaceparamslastmax
-- ----------------------------
DROP TABLE IF EXISTS `adpt_interfaceparamslastmax`;
CREATE TABLE `adpt_interfaceparamslastmax`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CFGID` decimal(10, 0) NULL DEFAULT NULL,
  `LASTEXETIME` datetime NULL DEFAULT NULL,
  `LASTVALDATE` datetime NULL DEFAULT NULL,
  `LASTVALDOUBLE` double NULL DEFAULT NULL,
  `LASTVALSTR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1038 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_interfacesource
-- ----------------------------
DROP TABLE IF EXISTS `adpt_interfacesource`;
CREATE TABLE `adpt_interfacesource`  (
  `SOURCEID` int NOT NULL AUTO_INCREMENT,
  `ACTIVESTATUS` decimal(1, 0) NULL DEFAULT 1,
  `AUTONDAYS` decimal(10, 0) NULL DEFAULT NULL,
  `AUTOTIME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `AUTOTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `BACKUPPATH` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CHANNELACCOUNT` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CHANNELPWD` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CHANNELTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `DBSQL` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `DEPNODATAGOFLAG` decimal(1, 0) NULL DEFAULT NULL,
  `DEPENDENCY` decimal(10, 0) NULL DEFAULT 0,
  `ENCODETYPE` decimal(10, 0) NULL DEFAULT NULL,
  `EXPSOURCECLASS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FILETYPE` decimal(10, 0) NULL DEFAULT NULL,
  `FILEPATH` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `MSG` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `SOURCEDESC` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SOURCENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SOURCETYPE` decimal(10, 0) NULL DEFAULT NULL,
  `STARTDATE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `STARTTIME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TABLEENDCHAR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TABLESPILITCHAR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TABLESTARTLINE` decimal(10, 0) NULL DEFAULT NULL,
  `TABLENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TARGEDBTABLE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TRANTYPE` decimal(10, 0) NULL DEFAULT NULL,
  `HOLIDAY` varchar(6) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `OUTFILEPATH` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `OUTFILENAME` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `OUTFILETYPE` decimal(3, 0) NULL DEFAULT 0,
  `OUTFILEENCODETYPE` decimal(3, 0) NULL DEFAULT 0,
  `AFTERCALLCLASS` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0',
  `PROJECTGROUP` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `WRITESPILITCHAR` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_TIME` datetime NULL DEFAULT NULL,
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `UPDATE_TIME` datetime NULL DEFAULT NULL,
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SOURCESECTYPE` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CUSTOM_BEFORE_EXECUTE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CUSTOM_AFTER_EXECUTE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `END_CHAR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ORDER_NUM` int NULL DEFAULT 0,
  `TARGET_DBSOURCE` int NULL DEFAULT 0,
  `DBSOURCE` int NULL DEFAULT 0 COMMENT '上游数据源',
  `NEW_LINE_CHAR` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '换行符',
  `SRC_DB_TABLES` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'SQL的源表',
  `autoflag` tinyint(1) NULL DEFAULT 0,
  `backupflag` tinyint(1) NULL DEFAULT 0,
  `batchexeflag` tinyint(1) NULL DEFAULT 0,
  `outfiletitleflag` tinyint(1) NULL DEFAULT 0,
  `outnodatagenfileflag` tinyint(1) NULL DEFAULT 0,
  `localfileflag` tinyint(1) NULL DEFAULT 0,
  `fileMultiFlag` tinyint(1) NULL DEFAULT 0,
  `OK_CHECK_FLAG` tinyint(1) NULL DEFAULT 0 COMMENT '是否等待标识文件',
  `OK_CHARS` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标识符(.OK)',
  `OK_WAIT_TIME` int NULL DEFAULT 0 COMMENT '标识等待时间(秒)',
  `TRC_TARGET_TB_FLAG` tinyint(1) NULL DEFAULT 0 COMMENT '是否清空目标表',
  PRIMARY KEY (`SOURCEID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2112271245 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_jobs_execute
-- ----------------------------
DROP TABLE IF EXISTS `adpt_jobs_execute`;
CREATE TABLE `adpt_jobs_execute`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序号',
  `SOURCEID` int NULL DEFAULT NULL COMMENT '适配器编号',
  `INSTANCE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '运行实例编号',
  `EXE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '用户',
  `STATUS` varchar(5) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '状态',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '第三方调度适配器' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_msglog
-- ----------------------------
DROP TABLE IF EXISTS `adpt_msglog`;
CREATE TABLE `adpt_msglog`  (
  `LOGID` decimal(10, 0) NOT NULL COMMENT '日志id',
  `ERRORCODE` decimal(10, 0) NULL DEFAULT NULL COMMENT '错误代码',
  `ERRORINFO` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '错误信息',
  `INGORE` decimal(65, 30) NULL DEFAULT 0.000000000000000000000000000000 COMMENT '是否忽略',
  `LEDGERDATE` datetime NULL DEFAULT NULL COMMENT '日期',
  `MSG` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '消息',
  `OPERATIONTIME` datetime NULL DEFAULT NULL COMMENT '操作时间',
  `OPERATIONTYPE` decimal(10, 0) NULL DEFAULT NULL COMMENT '操作类型',
  `PORTFOLIO` decimal(10, 0) NULL DEFAULT NULL COMMENT '组合',
  `STATUS` decimal(65, 30) NULL DEFAULT 0.000000000000000000000000000000 COMMENT '状态',
  `SOURCEID` decimal(10, 0) NULL DEFAULT NULL COMMENT '适配器id',
  `USERID` decimal(10, 0) NULL DEFAULT NULL COMMENT '用户id',
  PRIMARY KEY (`LOGID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '适配器消息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for adpt_uniondataset
-- ----------------------------
DROP TABLE IF EXISTS `adpt_uniondataset`;
CREATE TABLE `adpt_uniondataset`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `BASICDATASETID` decimal(10, 0) NULL DEFAULT NULL COMMENT '数据集id',
  `NAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '名称',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '联合数据集表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ads_bond_rate_change
-- ----------------------------
DROP TABLE IF EXISTS `ads_bond_rate_change`;
CREATE TABLE `ads_bond_rate_change`  (
  `START_DATE` datetime NULL DEFAULT NULL COMMENT '分析期初日期',
  `END_DATE` datetime NULL DEFAULT NULL COMMENT '分析期末日期',
  `PORT_ID` varchar(30) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '组合代码',
  `PORT_NAME` varchar(30) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '组合名称',
  `SEC_ID` varchar(30) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '债券代码',
  `SEC_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '债券名称',
  `START_BOND_RATE` varchar(30) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '分析开始债券评级',
  `END_BOND_RATE` varchar(30) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '分析结束债券评级',
  `START_ISSUER_RATE` varchar(30) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '分析开始债项评级',
  `END_ISSUER_RATE` varchar(30) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '分析结束债项评级',
  `RATE_AGENCY` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '评级机构名称',
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '债券评级变迁标签融合表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for analysis_sql
-- ----------------------------
DROP TABLE IF EXISTS `analysis_sql`;
CREATE TABLE `analysis_sql`  (
  `SOURCEID` int NULL DEFAULT NULL,
  `SOURCENAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TARGEDBTABLE` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `COLNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `COLNO` decimal(10, 0) NULL DEFAULT NULL,
  `DBSQL` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL,
  `COLSTR` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL,
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '解析sql表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for benchmark_config
-- ----------------------------
DROP TABLE IF EXISTS `benchmark_config`;
CREATE TABLE `benchmark_config`  (
  `seqno` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `effective_date_seqno` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '基准方案生效日期编号',
  `class_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资产分类编号',
  `parent_class_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '父级资产分类编号',
  `weight` decimal(30, 14) NULL DEFAULT NULL COMMENT '配置权重(%)',
  `benchmark_type` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '对比基准类型(01-指数，02-利率，03-收益率曲线，04-自定义数值)',
  `benchmark_id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '对比基准ID(关联指数/利率/收益率曲线表，自定义时为NULL)',
  `benchmark_value` decimal(30, 14) NULL DEFAULT NULL COMMENT '自定义对比基准(%,类型为4时有效)',
  `term_point` decimal(30, 14) NULL DEFAULT NULL COMMENT '收益率曲线期限点',
  `bp` decimal(30, 14) NULL DEFAULT NULL COMMENT '加减点（bp）',
  `is_edited` tinyint NULL DEFAULT NULL COMMENT '是否可以编辑(1-是,0-否)',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`seqno`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '基准配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for benchmark_effective_date
-- ----------------------------
DROP TABLE IF EXISTS `benchmark_effective_date`;
CREATE TABLE `benchmark_effective_date`  (
  `seqno` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `scheme_seqno` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '基准方案编号',
  `effective_date` date NOT NULL COMMENT '生效日期',
  `is_initial` tinyint NOT NULL DEFAULT 0 COMMENT '是否初始生效日期(1-是,0-否)',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`seqno`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '基准方案生效日期表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for benchmark_scheme
-- ----------------------------
DROP TABLE IF EXISTS `benchmark_scheme`;
CREATE TABLE `benchmark_scheme`  (
  `seqno` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `scheme_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '基准方案名称',
  `class_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资产分类编号',
  `effective_date` date NOT NULL COMMENT '初始生效日期',
  `effect_flag` tinyint NOT NULL COMMENT '删除标识(0-删除 1-有效)',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`seqno`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '基准方案表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cfg_analysis_card
-- ----------------------------
DROP TABLE IF EXISTS `cfg_analysis_card`;
CREATE TABLE `cfg_analysis_card`  (
  `code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点代码',
  `cards` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '卡片json',
  `create_user` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `create_time` timestamp NULL DEFAULT NULL COMMENT '创建时间',
  `update_user` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `update_time` timestamp NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`code`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '分析卡片配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cfg_label_monitor
-- ----------------------------
DROP TABLE IF EXISTS `cfg_label_monitor`;
CREATE TABLE `cfg_label_monitor`  (
  `LABEL_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标代码',
  `TEMPLATE_CODE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模板代码',
  `LABEL_INFO` varchar(10000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标信息集',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_TIME` timestamp NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` timestamp NOT NULL COMMENT '更新时间',
  `SORT` decimal(10, 0) NOT NULL DEFAULT 0 COMMENT '指标排序',
  PRIMARY KEY (`LABEL_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cfg_menu_template
-- ----------------------------
DROP TABLE IF EXISTS `cfg_menu_template`;
CREATE TABLE `cfg_menu_template`  (
  `MENU_CODE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '菜单编号',
  `TEMPLATE_CODE` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模板代码',
  `TEMPLATE_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模板名称',
  `API_PARAM_LIST` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `SEQ_NO` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'API编码',
  `IS_DEFAULT` decimal(10, 0) NULL DEFAULT 0 COMMENT '是否默认模板（0否 1是）',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_TIME` timestamp NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` timestamp NOT NULL COMMENT '更新时间',
  `template_type` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`TEMPLATE_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cfg_monitor_detail
-- ----------------------------
DROP TABLE IF EXISTS `cfg_monitor_detail`;
CREATE TABLE `cfg_monitor_detail`  (
  `MONITOR_CODE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '监控设置代码',
  `LABEL_CODE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标代码',
  `CLASS_INFO_CODES` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '组合范围编码集',
  `VIO_CFG` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '违规范围',
  `WARN_CFG` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '预警范围',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_TIME` timestamp NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` timestamp NOT NULL COMMENT '更新时间',
  `PORT_CLASSIFY` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '产品监控范围',
  `ASSET_CLASSIFY` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '资产监控范围',
  PRIMARY KEY (`MONITOR_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_ast_typename_map
-- ----------------------------
DROP TABLE IF EXISTS `cjc_ast_typename_map`;
CREATE TABLE `cjc_ast_typename_map`  (
  `TOP_CLASS_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '根节点维度编号',
  `BTN_CLASS_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '末节点维度编号',
  `SEC_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '证券编号',
  `CLASS_NAMES` varchar(1000) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '维度列表，逗号分隔',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`TOP_CLASS_CODE`, `BTN_CLASS_CODE`, `SEC_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '资产维度匹配表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_astrule
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_astrule`;
CREATE TABLE `cjc_class_astrule`  (
  `RULE_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则编号',
  `CLASS_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点编号',
  `RULE_TYPE` varchar(3) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '规则类型',
  `FIELD_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段代码',
  `MTD_CODE` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '比较方法',
  `MTD_PARAMS` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '比较参数',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `RULE_ORDER` int NULL DEFAULT 0,
  `RULE_TITLE` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '规则名称',
  `GROUP_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '名单ID',
  PRIMARY KEY (`RULE_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资产维度规则表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_astrule_logic
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_astrule_logic`;
CREATE TABLE `cjc_class_astrule_logic`  (
  `CLASS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `RULE_LOGIC` varchar(10000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_TIME` datetime NOT NULL,
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `UPDATE_TIME` datetime NOT NULL,
  `rule_maped_logic` varchar(4000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`CLASS_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_astrule_sql
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_astrule_sql`;
CREATE TABLE `cjc_class_astrule_sql`  (
  `TOP_CLASS_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '根节点维度编号',
  `BTN_CLASS_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '末节点维度编号',
  `TYPE_NAMES` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '维度中文名',
  `SQL_TEXT` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '动态维度SQL',
  PRIMARY KEY (`TOP_CLASS_CODE`, `BTN_CLASS_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资产维度动态语句' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_data_role
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_data_role`;
CREATE TABLE `cjc_class_data_role`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序号',
  `DATA_ROLE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '数据角色编号',
  `CLASS_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '分类编号',
  `CLASS_TYPE` int NOT NULL COMMENT '分类类型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据角色表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_data_user
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_data_user`;
CREATE TABLE `cjc_class_data_user`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序号',
  `USER_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '用户编号',
  `PORT_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合编号',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '用户组合表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_index_logic
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_index_logic`;
CREATE TABLE `cjc_class_index_logic`  (
  `INDEX_NAME` varchar(1024) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `INDEX_PARAMS` longtext CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标库关联逻辑',
  PRIMARY KEY (`INDEX_NAME`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '指标库关联逻辑表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_index_map
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_index_map`;
CREATE TABLE `cjc_class_index_map`  (
  `CLASS_INFO_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点编号',
  `INDEX_TEXT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标关联信息',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`CLASS_INFO_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '指标关联信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_index_map_bak_20260917
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_index_map_bak_20260917`;
CREATE TABLE `cjc_class_index_map_bak_20260917`  (
  `CLASS_INFO_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点编号',
  `INDEX_TEXT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标关联信息',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`CLASS_INFO_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '指标关联信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_info
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_info`;
CREATE TABLE `cjc_class_info`  (
  `CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '编号',
  `FATHERNODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '父类编号',
  `GROUPLEVEL` tinyint NULL DEFAULT NULL COMMENT '深度级别',
  `class_code` smallint NULL DEFAULT NULL COMMENT '分类编号',
  `ORDER_NO` int NULL DEFAULT NULL,
  `TYPE_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类信息名称',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入方法',
  `INPUT_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入用户',
  `TYPE_ENG_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '英文名',
  `CONNECT_SQL` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '连接SQL',
  `RELATED_FIELD` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '合并关键字',
  `LABEL_PARAMS` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '动态参数',
  `NOTE_ADDR` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'noteBook地址',
  `LABEL_DYNAMIC` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0' COMMENT '0:静态指标  1:动态指标',
  `TYPE_CODE` int NULL DEFAULT 1 COMMENT '类型编号  1:维度  2:分类',
  `ACTIVE_FLAG` decimal(1, 0) NULL DEFAULT 1 COMMENT '删除标志 0:删除，1:不删除',
  `TIME_FLAG` varchar(3) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '00' COMMENT '时序，时点指标库',
  `OBJECT_DIM` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标库层级',
  `TIME_CHOICE` varchar(3) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '时间序列',
  `menu_tag` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SORT_ORDER` smallint NULL DEFAULT 0 COMMENT '指标库排序',
  `is_public` tinyint(1) NULL DEFAULT 1,
  `INDEX_CODE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类代码',
  `LABEL_DESC` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签备注',
  `IS_TAG` tinyint(1) NULL DEFAULT NULL COMMENT '是否标签分类 0 否 1 是',
  `TAG_TYPE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签分类种类',
  `GROUP_ID` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '名单ID',
  `INV_AIM` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '某些资产分类中需要直接指定会计分类的类型',
  PRIMARY KEY (`CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '分类信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_info_bak_20260917
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_info_bak_20260917`;
CREATE TABLE `cjc_class_info_bak_20260917`  (
  `CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '编号',
  `FATHERNODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '父类编号',
  `GROUPLEVEL` tinyint NULL DEFAULT NULL COMMENT '深度级别',
  `class_code` smallint NULL DEFAULT NULL COMMENT '分类编号',
  `ORDER_NO` int NULL DEFAULT NULL,
  `TYPE_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类信息名称',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入方法',
  `INPUT_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入用户',
  `TYPE_ENG_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '英文名',
  `CONNECT_SQL` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '连接SQL',
  `RELATED_FIELD` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '合并关键字',
  `LABEL_PARAMS` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '动态参数',
  `NOTE_ADDR` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'noteBook地址',
  `LABEL_DYNAMIC` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0' COMMENT '0:静态指标  1:动态指标',
  `TYPE_CODE` int NULL DEFAULT 1 COMMENT '类型编号  1:维度  2:分类',
  `ACTIVE_FLAG` decimal(1, 0) NULL DEFAULT 1 COMMENT '删除标志 0:删除，1:不删除',
  `TIME_FLAG` varchar(3) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '00' COMMENT '时序，时点指标库',
  `OBJECT_DIM` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标库层级',
  `TIME_CHOICE` varchar(3) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '时间序列',
  `menu_tag` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SORT_ORDER` smallint NULL DEFAULT 0 COMMENT '指标库排序',
  `is_public` tinyint(1) NULL DEFAULT 1,
  `INDEX_CODE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类代码',
  `LABEL_DESC` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签备注',
  `IS_TAG` tinyint(1) NULL DEFAULT NULL COMMENT '是否标签分类 0 否 1 是',
  `TAG_TYPE` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签分类种类',
  `GROUP_ID` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '名单ID',
  `INV_AIM` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '某些资产分类中需要直接指定会计分类的类型',
  PRIMARY KEY (`CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '分类信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_info_enum_map
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_info_enum_map`;
CREATE TABLE `cjc_class_info_enum_map`  (
  `code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标库id',
  `enum_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`code`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '指标库字典关系表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_info_map
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_info_map`;
CREATE TABLE `cjc_class_info_map`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `CLASS_INFO_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分类信息ID',
  `RELATED_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联ID',
  `RELATED_TYPE` tinyint NOT NULL COMMENT '关联类型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入方法',
  `INPUT_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入用户',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '分类信息关联表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_info_map_bak_20260917
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_info_map_bak_20260917`;
CREATE TABLE `cjc_class_info_map_bak_20260917`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `CLASS_INFO_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分类信息ID',
  `RELATED_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联ID',
  `RELATED_TYPE` tinyint NOT NULL COMMENT '关联类型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入方法',
  `INPUT_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入用户',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '分类信息关联表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_report_map
-- ----------------------------
DROP TABLE IF EXISTS `cjc_class_report_map`;
CREATE TABLE `cjc_class_report_map`  (
  `REPORT_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '报表编号',
  `CLASS_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '文件夹编号',
  `REPORT_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '报表名称',
  `REPORT_PARAMS` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '报表参数',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `ORDER_NO` tinyint NULL DEFAULT 1,
  PRIMARY KEY (`REPORT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '报表信息匹配表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_dask_config
-- ----------------------------
DROP TABLE IF EXISTS `cjc_dask_config`;
CREATE TABLE `cjc_dask_config`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `BIZ_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '类型：ALGORITHM-金融算法 / DATA_MODEL-数据模型',
  `BIZ_CODE` varchar(128) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '算法/数据模型编码',
  `BIZ_NAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '算法/数据模型名称（冗余，列表直接展示）',
  `SPLIT_DIM` varchar(128) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '分拆维度：入参中的字段名',
  `SPLIT_DIM_DESC` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '分拆维度描述（冗余展示）',
  `DASK_PLAN` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT 'DASK执行计划，如 DASK_FUTURE；为空走代码默认',
  `DASK_TASK_SIZE` int NULL DEFAULT NULL COMMENT 'DASK任务并发数(占用worker数)；为空用选定worker数',
  `PURE` tinyint(1) NULL DEFAULT NULL COMMENT '是否纯计算 1=true 0=false；为空默认true',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE,
  UNIQUE INDEX `uk_biz`(`BIZ_TYPE` ASC, `BIZ_CODE` ASC) USING BTREE,
  INDEX `idx_biz_code`(`BIZ_CODE` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = 'DASK配置-算法/数据模型分拆维度' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_label_attr_cfg
-- ----------------------------
DROP TABLE IF EXISTS `cjc_label_attr_cfg`;
CREATE TABLE `cjc_label_attr_cfg`  (
  `seq_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `related_label_id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联标签编号',
  `label_decimal` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '小数位',
  `label_numdate_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '日期格式',
  `label_width` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字体宽度',
  `label_num_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数字格式',
  `label_desc` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '自定义标签名称',
  PRIMARY KEY (`seq_no`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '指标关联信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_label_cfg
-- ----------------------------
DROP TABLE IF EXISTS `cjc_label_cfg`;
CREATE TABLE `cjc_label_cfg`  (
  `DATA_SHEET_NAME` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标名称',
  `APP_SQL` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '指标SQL',
  `LABEL_PARAMS` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '指标SQL参数',
  PRIMARY KEY (`DATA_SHEET_NAME`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '静态指标' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_label_info
-- ----------------------------
DROP TABLE IF EXISTS `cjc_label_info`;
CREATE TABLE `cjc_label_info`  (
  `LABEL_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签编号',
  `LABEL_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABEL_DESC` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签描述',
  `LABEL_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签类型',
  `LABEL_SOURCE_TABLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标来源表',
  `LABEL_SOURCE_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABEL_CALC` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '标签算法',
  `LABEL_FLAG` tinyint(1) NULL DEFAULT NULL COMMENT '是否保存到算法库  0：保存 1：保存',
  `RELATED_FIELD` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '合并关键字',
  `NOTE_ADDR` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'noteBook地址',
  `LABEL_DYNAMIC` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0' COMMENT '0:静态指标  1:动态指标',
  `LABEL_DICTIONARY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RELATED_FLAG` int NULL DEFAULT 0 COMMENT '是否作为关联字段  0：否 1：是',
  `LABEL_WIDTH` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '字体宽度',
  `LABEL_DECIMAL` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '小数位',
  `LABEL_NUMDATE_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '日期格式',
  `LABEL_NUM_TYPE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数字格式',
  `LABEL_ALIAS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标连接别名',
  `PARAMS_FLAG` int NULL DEFAULT 0 COMMENT '是否作为参数字段  0：否 1：是',
  `PARAM_CTRL` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数控件',
  `LABEL_PARAMS` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '动态参数',
  `DATE_DIM` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '时间维度',
  `SORT_ORDER` smallint NULL DEFAULT 0 COMMENT '指标排序',
  `LABEL_PARAMS_IN` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '反向输入给Python等模型，特殊指标计算的动态参数',
  `LABEL_GROUP_NO` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`LABEL_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '标签表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_label_info_bak_20260917
-- ----------------------------
DROP TABLE IF EXISTS `cjc_label_info_bak_20260917`;
CREATE TABLE `cjc_label_info_bak_20260917`  (
  `LABEL_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签编号',
  `LABEL_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABEL_DESC` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签描述',
  `LABEL_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签类型',
  `LABEL_SOURCE_TABLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标来源表',
  `LABEL_SOURCE_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABEL_CALC` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '标签算法',
  `LABEL_FLAG` tinyint(1) NULL DEFAULT NULL COMMENT '是否保存到算法库  0：保存 1：保存',
  `RELATED_FIELD` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '合并关键字',
  `NOTE_ADDR` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'noteBook地址',
  `LABEL_DYNAMIC` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0' COMMENT '0:静态指标  1:动态指标',
  `LABEL_DICTIONARY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RELATED_FLAG` int NULL DEFAULT 0 COMMENT '是否作为关联字段  0：否 1：是',
  `LABEL_WIDTH` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '字体宽度',
  `LABEL_DECIMAL` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '小数位',
  `LABEL_NUMDATE_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '日期格式',
  `LABEL_NUM_TYPE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数字格式',
  `LABEL_ALIAS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标连接别名',
  `PARAMS_FLAG` int NULL DEFAULT 0 COMMENT '是否作为参数字段  0：否 1：是',
  `PARAM_CTRL` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数控件',
  `LABEL_PARAMS` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '动态参数',
  `DATE_DIM` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '时间维度',
  `SORT_ORDER` smallint NULL DEFAULT 0 COMMENT '指标排序',
  `LABEL_PARAMS_IN` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '反向输入给Python等模型，特殊指标计算的动态参数',
  PRIMARY KEY (`LABEL_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '标签表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_label_params
-- ----------------------------
DROP TABLE IF EXISTS `cjc_label_params`;
CREATE TABLE `cjc_label_params`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `PARAM_CTRL` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数控件主键',
  `IND_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标库id',
  `FIELD_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数名字',
  `PARAM_DESC` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数描述',
  `PARAM` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '控件类型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `SOURCE_TABLE` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '来源表',
  `REQUIRE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否必须参数',
  `CALC_METHOD` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '比较方法',
  `LABEL_DYNAMIC` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0' COMMENT '0:静态指标  1:动态指标',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_label_params_bak_20260917
-- ----------------------------
DROP TABLE IF EXISTS `cjc_label_params_bak_20260917`;
CREATE TABLE `cjc_label_params_bak_20260917`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `PARAM_CTRL` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数控件主键',
  `IND_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标库id',
  `FIELD_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数名字',
  `PARAM_DESC` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数描述',
  `PARAM` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '控件类型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `SOURCE_TABLE` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '来源表',
  `REQUIRE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否必须参数',
  `CALC_METHOD` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '比较方法',
  `LABEL_DYNAMIC` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0' COMMENT '0:静态指标  1:动态指标',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_label_params_ctrl
-- ----------------------------
DROP TABLE IF EXISTS `cjc_label_params_ctrl`;
CREATE TABLE `cjc_label_params_ctrl`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `PARAM_NAME` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数名字',
  `PARAM_DESC` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数描述',
  `PARAM_TYPE` varchar(10) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数类型',
  `PARAM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '内容选择',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '参数控件配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_label_sat_field
-- ----------------------------
DROP TABLE IF EXISTS `cjc_label_sat_field`;
CREATE TABLE `cjc_label_sat_field`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `BUS_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型',
  `FIELD` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务字段',
  `ALGO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '统计算法',
  `ALGO_PARAMS` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '算法参数',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `ALGO_TYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '01' COMMENT '算法类型。01:聚合/统计行的列汇总计算;02:同一行的列计算',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '字段统计算法配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_view
-- ----------------------------
DROP TABLE IF EXISTS `cjc_view`;
CREATE TABLE `cjc_view`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `LABEL_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签类型',
  `VIEW_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '视图名称',
  `VIEW_PARAMS` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '视图参数',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `API_DESC` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '服务描述',
  `API_ADDRESS` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '接口地址',
  `CLASS_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '目录id',
  PRIMARY KEY (`SEQ_NO`) USING BTREE,
  INDEX `cjcview_index1`(`VIEW_NAME` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '视图表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_zzqs
-- ----------------------------
DROP TABLE IF EXISTS `cjc_zzqs`;
CREATE TABLE `cjc_zzqs`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `CLASS_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类名',
  `PUB_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '发布名称',
  `PUB_PARAM_CTRL` json NULL COMMENT '查询参数控件JSON',
  `PUBLICATION` json NULL COMMENT '发布内容 页面的JSON',
  `PUB_TYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '共有私有属性 00/01',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `PUB_DESC` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '组件描述',
  `THUMB_VIEW` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '组件截图',
  `TAGS` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '组件标签',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '自助取数配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_zzqs_json
-- ----------------------------
DROP TABLE IF EXISTS `cjc_zzqs_json`;
CREATE TABLE `cjc_zzqs_json`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `CLASS_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类名',
  `PUB_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '发布名称',
  `PUB_PARAM_CTRL` json NULL COMMENT '查询参数控件JSON',
  `PUBLICATION` json NULL COMMENT '发布内容 页面的JSON',
  `PUB_TYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '共有私有属性 00/01',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `PUB_DESC` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '组件描述',
  `THUMB_VIEW` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '组件截图',
  `TAGS` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '组件标签',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '自助取数配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for compliance_group
-- ----------------------------
DROP TABLE IF EXISTS `compliance_group`;
CREATE TABLE `compliance_group`  (
  `GROUP_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名单代码',
  `GROUP_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名单名称',
  `GROUP_NATURE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名单性质',
  `FUNDS_SOURCE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资金来源',
  `GROUP_SOURCE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名单来源',
  `INS_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构',
  `APPLY_SCOPE` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '适用范围',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '合规名单' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for dwd_ptl_info_xsong
-- ----------------------------
DROP TABLE IF EXISTS `dwd_ptl_info_xsong`;
CREATE TABLE `dwd_ptl_info_xsong`  (
  `PORT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '组合代码',
  `PORT_RE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合简称',
  `PORT_NAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合名称',
  `CCY` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '币种',
  `INVEST_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '会计分类',
  `PORT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合类型',
  `DEAL_DEPT` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '所属部门',
  `DEAL_DEPT2` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '所属子部门',
  `MANAGECORP` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '管理人',
  `CUSTODIAN` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '托管人',
  `MANAGERS` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '投资经理',
  `MJFS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '募集方式',
  `RISK_LEVEL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '风险等级',
  `PROFIT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '是否现金管理类',
  `VDATE` date NULL DEFAULT NULL COMMENT '产品起息日',
  `MDATE` date NULL DEFAULT NULL COMMENT '产品到期日',
  `CL_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '策略类型',
  `MKT_BENCHMARK` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '市场基准',
  `CON_BENCHMARK` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准',
  `INT_BENCHMARK` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '内部基准',
  `CAPITAL_SOURCE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资金来源',
  `OPEN_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '开放类型',
  `START_DATE` date NOT NULL COMMENT '拉链开始日',
  `END_DATE` date NULL DEFAULT NULL COMMENT '拉链结束日',
  `OTHER1_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留1)',
  `OTHER1_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留1)',
  `OTHER2_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留2)',
  `OTHER2_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留2)',
  `OTHER3_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留3)',
  `OTHER3_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留3)',
  `OTHER4_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留4)',
  `OTHER4_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留4)',
  `OTHER5_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留5)',
  `OTHER5_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留5)',
  `OTHER6_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留6)',
  `OTHER6_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留6)',
  `OTHER7_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留7)',
  `OTHER7_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留7)',
  `OTHER8_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留8)',
  `OTHER8_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留8)',
  `OTHER9_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留9)',
  `OTHER9_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留9)',
  `OTHER10_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留10)',
  `OTHER10_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留10)',
  `CREATE_USER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '导入方法',
  `PORT_NATURE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合性质',
  `KBJJC` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '可比基金池',
  `IS_MODIFY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '是否覆盖',
  `HOLDING_DATE` date NULL DEFAULT NULL COMMENT '建仓完成期',
  `HOLDING_DATE_UNIT` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '建仓期单位',
  `EFFECTIVE_STATUS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '生效状态',
  `HOLDING_DAYS` bigint NULL DEFAULT NULL COMMENT '建仓期',
  `OPEN_FREQUENCY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '开放频率',
  `MKT_BENCHMARK_DESC` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '市场基准说明',
  `CON_BENCHMARK_DESC` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准说明',
  `INT_BENCHMARK_DESC` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '内部基准说明',
  `PORT_SERIES` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合系列',
  `OUT_ASSET_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '委外资产ID',
  `RAISE_START_DATE` date NULL DEFAULT NULL COMMENT '募集开始日',
  `SUB_BASE` decimal(30, 4) NULL DEFAULT NULL COMMENT '认购起点',
  `INVEST_TYPE_RATIO` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '投资资产类型及比例',
  `VAL_FREQUENCY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '估值频率',
  `RUN_MODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '运行方式',
  `SALE_TARGET` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '客户类型',
  `SPV_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT 'SPV分类',
  `SPV_IN_RATEGY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT 'SPV投资策略',
  `SPV_KH_BENCHMARK` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT 'SPV考核基准',
  `PORT_SERIES_XF` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合系列细分',
  `PARENT_PORT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '所属产品',
  `LIQUIDATION_DATE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '清盘日',
  `AGENCY` json NULL COMMENT '代销机构',
  `SALEAREA` json NULL COMMENT '销售区域',
  `CON_BENCHMARK_UP` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准_上限',
  `CON_BENCHMARK_DOWN` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准_下限',
  `CON_BENCHMARK_AVG` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准_平均',
  `ASSIST_MANAGERS` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '辅助投资经理',
  `FIRST_OPEN_DATE` date NULL DEFAULT NULL COMMENT '首次开放日',
  `SHORT_TERM` bigint NULL DEFAULT NULL COMMENT '最短持有期限(天)',
  `DIVID_MECHANISM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '分红机制',
  `EXCESS_RETURN` decimal(30, 4) NOT NULL COMMENT '超额收益分成比例（%）',
  `INVEST_TEAMS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '主投团队',
  `ASSIST_INVEST_TEAMS` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '辅投团队',
  `IS_PPEN_DAILY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '是否每日开放',
  `INVEST_NATURE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '产品投资性质',
  `IS_OVER_HALF` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '是否允许单一投资者投资份额超过50%',
  `IS_SINGLE_INVESTOR` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '面向单一投资者发行',
  `PRODUCT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '产品类型',
  `AUXILIARY_INVESTMENT_TEAM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '辅投团队',
  `IS_OPEN_DAILY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '是否每日开放',
  `PORT_TERM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '产品期限',
  `MULT_SHR_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '多份额标识（1普通产品/2母产品/3子产品）',
  `FIRST_NAV_C` decimal(30, 14) NULL DEFAULT NULL COMMENT '子产品成立日单位净值',
  `PORT_STAT` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '产品状态',
  `FUND_MANAGERS_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '投资经理账号',
  `INVEST_TREM_DAYS` bigint NULL DEFAULT NULL COMMENT '产品期限（天）',
  `ASSET_PLAN_TYPE1` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划一级分类',
  `ASSET_PLAN_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划二级分类',
  `ASSET_PLAN_TYPE3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划三级分类',
  `ASSET_PLAN_TYPE4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划四级分类',
  `ASSET_PLAN_TYPE5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划五级分类',
  `PORT_LABEL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '产品标签',
  PRIMARY KEY (`PORT_ID`, `START_DATE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '组合主数据(拉链表)' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for dwd_ptl_info_xsong_tmp
-- ----------------------------
DROP TABLE IF EXISTS `dwd_ptl_info_xsong_tmp`;
CREATE TABLE `dwd_ptl_info_xsong_tmp`  (
  `PORT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '组合代码',
  `PORT_RE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合简称',
  `PORT_NAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合名称',
  `CCY` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '币种',
  `INVEST_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '会计分类',
  `PORT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合类型',
  `DEAL_DEPT` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '所属部门',
  `DEAL_DEPT2` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '所属子部门',
  `MANAGECORP` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '管理人',
  `CUSTODIAN` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '托管人',
  `MANAGERS` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '投资经理',
  `MJFS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '募集方式',
  `RISK_LEVEL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '风险等级',
  `PROFIT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '是否现金管理类',
  `VDATE` date NULL DEFAULT NULL COMMENT '产品起息日',
  `MDATE` date NULL DEFAULT NULL COMMENT '产品到期日',
  `CL_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '策略类型',
  `MKT_BENCHMARK` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '市场基准',
  `CON_BENCHMARK` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准',
  `INT_BENCHMARK` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '内部基准',
  `CAPITAL_SOURCE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资金来源',
  `OPEN_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '开放类型',
  `START_DATE` date NOT NULL COMMENT '拉链开始日',
  `END_DATE` date NULL DEFAULT NULL COMMENT '拉链结束日',
  `OTHER1_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留1)',
  `OTHER1_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留1)',
  `OTHER2_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留2)',
  `OTHER2_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留2)',
  `OTHER3_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留3)',
  `OTHER3_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留3)',
  `OTHER4_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留4)',
  `OTHER4_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留4)',
  `OTHER5_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留5)',
  `OTHER5_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留5)',
  `OTHER6_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留6)',
  `OTHER6_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留6)',
  `OTHER7_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留7)',
  `OTHER7_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留7)',
  `OTHER8_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留8)',
  `OTHER8_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留8)',
  `OTHER9_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留9)',
  `OTHER9_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留9)',
  `OTHER10_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合一级分类(预留10)',
  `OTHER10_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合二级分类(预留10)',
  `CREATE_USER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '导入方法',
  `PORT_NATURE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合性质',
  `KBJJC` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '可比基金池',
  `IS_MODIFY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '是否覆盖',
  `HOLDING_DATE` date NULL DEFAULT NULL COMMENT '建仓完成期',
  `HOLDING_DATE_UNIT` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '建仓期单位',
  `EFFECTIVE_STATUS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '生效状态',
  `HOLDING_DAYS` bigint NULL DEFAULT NULL COMMENT '建仓期',
  `OPEN_FREQUENCY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '开放频率',
  `MKT_BENCHMARK_DESC` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '市场基准说明',
  `CON_BENCHMARK_DESC` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准说明',
  `INT_BENCHMARK_DESC` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '内部基准说明',
  `PORT_SERIES` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合系列',
  `OUT_ASSET_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '委外资产ID',
  `RAISE_START_DATE` date NULL DEFAULT NULL COMMENT '募集开始日',
  `SUB_BASE` decimal(30, 4) NULL DEFAULT NULL COMMENT '认购起点',
  `INVEST_TYPE_RATIO` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '投资资产类型及比例',
  `VAL_FREQUENCY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '估值频率',
  `RUN_MODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '运行方式',
  `SALE_TARGET` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '客户类型',
  `SPV_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT 'SPV分类',
  `SPV_IN_RATEGY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT 'SPV投资策略',
  `SPV_KH_BENCHMARK` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT 'SPV考核基准',
  `PORT_SERIES_XF` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组合系列细分',
  `PARENT_PORT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '所属产品',
  `LIQUIDATION_DATE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '清盘日',
  `AGENCY` json NULL COMMENT '代销机构',
  `SALEAREA` json NULL COMMENT '销售区域',
  `CON_BENCHMARK_UP` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准_上限',
  `CON_BENCHMARK_DOWN` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准_下限',
  `CON_BENCHMARK_AVG` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合约基准_平均',
  `ASSIST_MANAGERS` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '辅助投资经理',
  `FIRST_OPEN_DATE` date NULL DEFAULT NULL COMMENT '首次开放日',
  `SHORT_TERM` bigint NULL DEFAULT NULL COMMENT '最短持有期限(天)',
  `DIVID_MECHANISM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '分红机制',
  `EXCESS_RETURN` decimal(30, 4) NOT NULL COMMENT '超额收益分成比例（%）',
  `INVEST_TEAMS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '主投团队',
  `ASSIST_INVEST_TEAMS` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '辅投团队',
  `IS_PPEN_DAILY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '是否每日开放',
  `INVEST_NATURE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '产品投资性质',
  `IS_OVER_HALF` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '是否允许单一投资者投资份额超过50%',
  `IS_SINGLE_INVESTOR` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '面向单一投资者发行',
  `PRODUCT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '产品类型',
  `AUXILIARY_INVESTMENT_TEAM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '辅投团队',
  `IS_OPEN_DAILY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '是否每日开放',
  `PORT_TERM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '产品期限',
  `MULT_SHR_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '多份额标识（1普通产品/2母产品/3子产品）',
  `FIRST_NAV_C` decimal(30, 14) NULL DEFAULT NULL COMMENT '子产品成立日单位净值',
  `PORT_STAT` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '产品状态',
  `FUND_MANAGERS_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '投资经理账号',
  `INVEST_TREM_DAYS` bigint NULL DEFAULT NULL COMMENT '产品期限（天）',
  `ASSET_PLAN_TYPE1` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划一级分类',
  `ASSET_PLAN_TYPE2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划二级分类',
  `ASSET_PLAN_TYPE3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划三级分类',
  `ASSET_PLAN_TYPE4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划四级分类',
  `ASSET_PLAN_TYPE5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资管计划五级分类',
  `PORT_LABEL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '产品标签',
  PRIMARY KEY (`PORT_ID`, `START_DATE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '组合主数据(拉链表)' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for export_task
-- ----------------------------
DROP TABLE IF EXISTS `export_task`;
CREATE TABLE `export_task`  (
  `TASK_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '任务主键及对外任务标识',
  `FUNCTION_NAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '功能名称',
  `FUNCTION_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '功能代码',
  `USER_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '创建用户ID',
  `USER_NAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '创建用户名称',
  `FILE_TYPE` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'CSV/XLSX/ZIP',
  `BUSINESS_PARAMS` json NOT NULL COMMENT '业务参数快照',
  `VIEW_PARAMS` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '下载中心展示的页面查询参数',
  `PARAM_MD5` char(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '规范化业务参数MD5',
  `STATUS` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING' COMMENT '当前任务状态',
  `RETRY_COUNT` int NOT NULL DEFAULT 0 COMMENT '重试次数',
  `WORKER_NODE` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '实际执行Python节点URL',
  `REUSLT_FILE` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '完整文件路径，含文件名',
  `FILE_NAME` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '下载文件名',
  `FILE_BYTE_SIZE` bigint NULL DEFAULT NULL COMMENT '文件总字节数',
  `FILE_SIZE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '展示用文件大小',
  `TOTAL_ROWS` bigint NULL DEFAULT NULL COMMENT '导出数据总条数，不包含表头',
  `EXPORT_DURATION_MS` bigint NULL DEFAULT NULL COMMENT 'Python接收任务到文件生成完成耗时（毫秒）',
  `DOWNLOAD_TIME` datetime(3) NULL DEFAULT NULL COMMENT '首次成功下载时间',
  `ERROR_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '错误码',
  `ERROR_MESSAGE` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '错误摘要',
  `CREATED_TIME` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `UPDATE_TIME` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `LOCK_VERSION` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `DEL_FLAG` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除标记 0:正常 1:已删除',
  `DELETE_TIME` datetime(3) NULL DEFAULT NULL COMMENT '逻辑删除时间',
  PRIMARY KEY (`TASK_ID`) USING BTREE,
  INDEX `IDX_EXPORT_TASK_DISPATCH`(`STATUS` ASC, `CREATED_TIME` ASC, `TASK_ID` ASC) USING BTREE,
  INDEX `IDX_EXPORT_TASK_RUNNING_TIMEOUT`(`STATUS` ASC, `UPDATE_TIME` ASC, `TASK_ID` ASC) USING BTREE,
  INDEX `IDX_EXPORT_TASK_USER_STATUS`(`USER_ID` ASC, `STATUS` ASC, `CREATED_TIME` ASC, `TASK_ID` ASC) USING BTREE,
  INDEX `IDX_EXPORT_TASK_MD5`(`USER_ID` ASC, `FUNCTION_CODE` ASC, `PARAM_MD5` ASC, `STATUS` ASC, `CREATED_TIME` ASC, `TASK_ID` ASC) USING BTREE,
  INDEX `IDX_EXPORT_TASK_CREATED_TIME`(`CREATED_TIME` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '异步导出任务' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_auto_plan
-- ----------------------------
DROP TABLE IF EXISTS `flow_auto_plan`;
CREATE TABLE `flow_auto_plan`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署ID',
  `PROCDEFID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程定义ID',
  `SCENEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景编号',
  `NODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点ID',
  `DEALOPT` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理操作 agree - 同意  reject - 驳回 disagree - 不同意/终止 revocation - 撤回 save - 保存',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`ID`) USING BTREE,
  INDEX `IDX_FLOW_AUTO_DEPMIDNODEID`(`DEPMID` ASC, `NODEID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程自动审批策略表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_deploy
-- ----------------------------
DROP TABLE IF EXISTS `flow_deploy`;
CREATE TABLE `flow_deploy`  (
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署ID',
  `PROCDEFID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程定义ID',
  `SCENEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景编号',
  `ORGANCODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构号',
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务编号 类似之前的模块号',
  `ORGANTYPE` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构类型',
  `FLOWNAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程名称',
  `FLOWDESC` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '流程描述',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署状态 E - 有效 D - 删除 S - 挂起',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1 启用作为标准产品库配置字段',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  `CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `CREATEORGAN` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建机构',
  `UPDATER` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '记录更新人',
  `UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`DEPMID`) USING BTREE,
  INDEX `IDX_FLOW_DEPLOY_ORGANBUSINESS`(`ORGANCODE` ASC, `MODULEID` ASC) USING BTREE,
  INDEX `IDX_FLOW_DEPLOY_BUSINESS`(`MODULEID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程部署表 表中可能会存在共享的流程部署ID 所以业务查找时 记得根据机构号 场景号 先查找 查不到根据场景号查找' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_event
-- ----------------------------
DROP TABLE IF EXISTS `flow_event`;
CREATE TABLE `flow_event`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `ORGANCODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构号',
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模块编号',
  `SRVNAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '服务名称',
  `SRVPATH` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '服务地址',
  `METHODNM` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '方法名',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程事件信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_node
-- ----------------------------
DROP TABLE IF EXISTS `flow_node`;
CREATE TABLE `flow_node`  (
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署ID',
  `PROCDEFID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程定义ID',
  `NODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点ID',
  `NODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点名称',
  `NODEDESC` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点描述',
  `NODETP` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点类型 同 activiti节点类型',
  `DEALTYPE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '1' COMMENT '办理类型 1- 审批 2 - 经办 3- 复核 4 - 记账 5 - 受理',
  `NODESEQ` int NOT NULL COMMENT '节点序号 用来标识 节点顺序 后续用来找到第一个节点位置',
  `SUBDEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '子流程部署ID',
  `PAGEID` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点上挂在的表单ID',
  `AGREE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '同意按钮名称 如果同意按钮为空 或者 \'\' 代表不显示 同意按钮 (会签、并行网关、互斥网关 子流程为空)\n            pass - 通过 agree - 同意 charge - 记账 submit - 提交\n            ',
  `REJECT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '退回按钮名称 , 如果字段未null 或者 \'\' 代表没有退回按钮 不需要显示退回按钮 (并行网关、互斥网关 子流程为空)\n            reject - 退回 nopass - 不通过 refuse - 拒绝',
  `SAVE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '保存按钮 如果按钮为空 或者 \'\' 代表界面不显示保存按钮 (会签、并行网关、互斥网关 子流程为空)\n             save - 保存',
  `TITLE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '意见框标题 如果意见框标题为空 代表 意见框不显示 (会签、并行网关、互斥网关、子流程为空) \n            rejectadvice - 退回意见  approveadvice - 审批意见 auditadvice - 审核意见',
  `REVOCATION` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '撤回按钮 如果按钮为空 或者 \'\' 则表示当前 节点不能被撤回 页面不显示撤回 按钮 (会签、并行网关、互斥网关 子流程为空)\n            revocation - 撤回  撤回可在全局变量中强制关闭\n            ',
  `DISAGREE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '不同意按钮 如果不同意按钮为空 或者 \'\' 代表不显示不同意按钮 (并行网关 子流程 互斥网关 为空)\n            disagree - 不同意 end - 终止流程  不同意可在全局配置中关闭',
  `ASSIGNSUBJECT` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否能指定下一步办理人 可在全局配置中关闭 (是否有两根前进线)',
  `DELEGATION` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否允许委托 委托业务可通过 系统参数变量关闭 或者 强制打开  可在全局变量中关闭',
  `TURNMANAGER` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否允许转办  可在全局变量中强制关闭',
  `ASSIGNAGREENODE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否允许提交时指定节点 可在全局变量中关闭',
  `ASSIGNREJECTNODE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否允许退回到指定节点 可在全局变量中关闭',
  `DEFAULTREJECTFIRSTNODE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '默认退回到起始节点 可在全局变量中关闭',
  `AUTOROAM` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否能自动流转 根据配置的场景事件  自动计算满足的条件 然后运行提交根据场景计算那些场景服务 可能是退回 也可能是提交 看场景配置 可在全局变量中配置关闭',
  `REMIND` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否允许催办 可在全局变量中禁止',
  `ISCOUNTERSIGN` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否会签节点 可在全局变量中关闭会签功能',
  `ISSUBPROC` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否子流程',
  `ISMSG` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否发送任务通知 可在全局变量中配置 当前节点是否通知 如果通知需要找到当前人支持的通知类型 邮箱 短信 OA 等',
  `COUNTERSIGNORDER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '会签执行顺序  parallel - 并行 , serial - 串行 ',
  `INGOINGS` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点入线集合 集合中以 , 作为分隔',
  `OUTGOINGS` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点出线集合 集合中以 , 作为分隔',
  `PRENODEIDS` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '前置节点集合 每个id以逗号分隔',
  `POSTNODEIDS` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '后置节点集合 以逗号分隔',
  `AGGREGATEINMODE` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'serial' COMMENT '聚合流入模式 \n            serial - 串行 任意线到达即启动此节点，其他未处理的前置任务将自动放弃\n            parallel - 并行 必须等到全部前置节点任务运行完 才开启此节点 (并行网关、 会签)',
  `SPLITMODE` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'RELOAD' COMMENT '拆分流出模式\n            RELOAD - 重置模式 重新进入本节点后，全部后置节点未完成的任务，将自动舍弃，重新根据条件生成',
  `ATTACHMENT` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否存在附件',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1 启用 用来标识第一个节点拥有删除功能 同时出发删除的业务事件',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  `batchroam` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0',
  PRIMARY KEY (`DEPMID`, `NODEID`) USING BTREE,
  INDEX `IDX_FLOW_NODE_DEPMIDTYPE`(`DEPMID` ASC, `NODETP` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程节点信息表 存储流程中的节点信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_node_event
-- ----------------------------
DROP TABLE IF EXISTS `flow_node_event`;
CREATE TABLE `flow_node_event`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '流程部署ID',
  `PROCDEFID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '流程定义ID',
  `NODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点ID',
  `NODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点名称',
  `DEALOPT` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '办理操作 agree - 同意  reject - 驳回 disagree - 不同意/终止 revocation - 撤回 save - 保存 delete - 删除',
  `EVENTLOCATION` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行位置 preexc- 执行前  afterexc- 执行后 ',
  `SCENEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '场景编号',
  `EVENTID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '事件ID',
  `EXCVAR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行变量名称(可参与后续运算) 同一个task 的变量可能会重复 导致覆盖 默认放入的变量名称将是 返回的类名称小写 这里填写未放入流程变量中的变量名称 默认是方法名称',
  `FIELD1` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1 启用字段用来存储计算变量的取值表达式',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3 - 暂时用来作为节点事件顺序使用',
  `CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  PRIMARY KEY (`ID`) USING BTREE,
  INDEX `IDX_FLOW_EVENT_DEPMID`(`DEPMID` ASC, `NODEID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程节点事件配置 （普通节点 会签节点 是否需要执行事件）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_node_power
-- ----------------------------
DROP TABLE IF EXISTS `flow_node_power`;
CREATE TABLE `flow_node_power`  (
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署ID',
  `PROCDEFID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程定义ID',
  `NODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点ID',
  `SJTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体类型 1:用户,2:角色,3:投组,4:部门,5:机构,6:汇报线,7:参与人(发起人、上步处理人)\n            8: 共享角色(同机构、同部门)',
  `SJCODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体编号 参与人 共享角色是特殊编号  后续单独实现',
  `FILTERTYPE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '过滤类型 1 - 机构过滤 ',
  `NODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点名称',
  `FIELD1` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1 - 暂时用来存储 主体名称 sjname',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`DEPMID`, `NODEID`, `SJTYPE`, `SJCODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程节点权限分配表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_node_power_plan
-- ----------------------------
DROP TABLE IF EXISTS `flow_node_power_plan`;
CREATE TABLE `flow_node_power_plan`  (
  `PLANID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '权限分配方案ID',
  `SJTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体类型 1:用户,2:角色,3:投组,4:部门,5:机构,6:汇报线,7:参与人(发起人、上步处理人)\n            8: 共享角色(同机构、同部门)',
  `SJCODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体编号 参与人 共享角色是特殊编号  后续单独实现',
  `FILTERTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '过滤类型 1 - 机构类型',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`PLANID`, `SJTYPE`, `SJCODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程权限分配方案子表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_node_roam
-- ----------------------------
DROP TABLE IF EXISTS `flow_node_roam`;
CREATE TABLE `flow_node_roam`  (
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署ID',
  `PROCDEFID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程定义ID',
  `SOURCEREFNODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '源节点ID',
  `SOURCENODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点名称',
  `TARGETREFNODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目标节点ID',
  `TARGETNODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '目标节点名称',
  `DIRECTIONID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '线ID',
  `DIRECTIONNM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '线名称',
  `SCENEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景编号',
  `DYCREATE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否动态创建',
  `REJECTDIRECT` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否退回线',
  `ISDEFAULT` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否默认',
  `CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`DEPMID`, `SOURCEREFNODE`, `TARGETREFNODEID`) USING BTREE,
  INDEX `IDX_FLOW_ROAM_NODE_DEPMID`(`DEPMID` ASC, `SOURCEREFNODE` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程节点流转配置信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_plan
-- ----------------------------
DROP TABLE IF EXISTS `flow_plan`;
CREATE TABLE `flow_plan`  (
  `PLANID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '权限分配方案ID',
  `PLANNM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '方案名称',
  `ORGANCODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构号',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`PLANID`) USING BTREE,
  INDEX `IDX_FLOW_PLAN_ORGANCODE`(`ORGANCODE` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程权限分配方案主表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_process
-- ----------------------------
DROP TABLE IF EXISTS `flow_process`;
CREATE TABLE `flow_process`  (
  `BUSINESSKEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务KEY',
  `BUSINESSNO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务编号',
  `PROCVERSION` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程版本信息',
  `ORGANCODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构号',
  `ORGANTYPE` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构类型',
  `PROCESSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程实例ID',
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署ID',
  `PROCDEFID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程定义ID',
  `STARTTIME` bigint NULL DEFAULT NULL COMMENT '流程开始时间',
  `DEALTIME` bigint NULL DEFAULT NULL COMMENT '流程结束时间',
  `PROCACTIVATE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '流程运行信息  1 - 正在执行  2 - 终止 3 - 挂起 4 - 作废/撤销 5 - 执行完成',
  `OBUSINESSKEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '维护的流程业务KEY',
  `CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1 存资金1.0的是否撤销流程字段 1 - 代表撤销流程 其他不是',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  `TASKSTATENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务状态中文名称',
  `NODESEQ` int NULL DEFAULT NULL COMMENT '节点序号 用来标识 节点顺序 后续用来找到第一个节点位置',
  `TASKID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务ID',
  `busi_primary_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `is_revocation_flag` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'N',
  PRIMARY KEY (`BUSINESSKEY`, `BUSINESSNO`, `PROCVERSION`) USING BTREE,
  UNIQUE INDEX `IDX_FLOW_PROCESS_PROCESSID`(`PROCESSID` ASC) USING BTREE,
  INDEX `IDX_FLOW_PROCESS_BUSINESSNO`(`BUSINESSNO` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程运行实例表 当前正在运行的流程实例 一个流程实例对应多个运行实例' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_process_deal
-- ----------------------------
DROP TABLE IF EXISTS `flow_process_deal`;
CREATE TABLE `flow_process_deal`  (
  `TASKID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务ID',
  `PROCESSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程实例ID',
  `SJTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体类型 1:用户,2:角色,3:投组,4:部门,5:机构,6:汇报线,7:参与人(发起人、上步处理人)\n            8: 共享角色(同机构、同部门)',
  `SJCODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体编号 参与人 共享角色是特殊编号  后续单独实现',
  `FILTERTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '过滤类型 1 - 过滤类型',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`TASKID`, `PROCESSID`, `SJTYPE`, `SJCODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程任务指定办理信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_process_his
-- ----------------------------
DROP TABLE IF EXISTS `flow_process_his`;
CREATE TABLE `flow_process_his`  (
  `BUSINESSKEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务KEY',
  `BUSINESSNO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务编号',
  `PROCVERSION` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程版本信息',
  `ORGANCODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构号',
  `ORGANTYPE` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构类型',
  `PROCESSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程实例ID',
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署ID',
  `PROCDEFID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程定义ID',
  `STARTTIME` bigint NULL DEFAULT NULL COMMENT '流程开始时间',
  `DEALTIME` bigint NULL DEFAULT NULL COMMENT '流程结束时间',
  `PROCACTIVATE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '流程运行信息  1 - 正在执行  2 - 终止 3 - 挂起 4 - 作废/撤销 5 - 执行完成',
  `OBUSINESSKEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '维护的流程业务KEY',
  `CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATTIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1 存资金1.0的是否撤销流程字段 1 - 代表撤销流程 其他不是',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  `TASKID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务ID',
  `NODESEQ` int NULL DEFAULT NULL COMMENT '节点序号 用来标识 节点顺序 后续用来找到第一个节点位置',
  `TASKSTATENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务状态中文名称',
  `is_revocation_flag` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'N',
  `busi_primary_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`BUSINESSKEY`, `BUSINESSNO`, `PROCVERSION`, `PROCESSID`) USING BTREE,
  UNIQUE INDEX `IDX_FLOW_PROCESS_HIS_PROCESSID`(`PROCESSID` ASC) USING BTREE,
  INDEX `IDX_FLOW_PROCESS_HIS_BUSINESSID`(`BUSINESSNO` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程实例历史表 ' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_process_next_deal
-- ----------------------------
DROP TABLE IF EXISTS `flow_process_next_deal`;
CREATE TABLE `flow_process_next_deal`  (
  `TASKID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务ID',
  `PROCESSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程实例ID',
  `SJTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体类型 1:用户,2:角色,3:投组,4:部门,5:机构,6:汇报线,7:参与人(发起人、上步处理人)\n            8: 共享角色(同机构、同部门)',
  `SJCODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体编号 参与人 共享角色是特殊编号  后续单独实现',
  `FILTERTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '过滤类型 1 - 过滤类型',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`TASKID`, `PROCESSID`, `SJTYPE`, `SJCODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程任务指定办理信息 用来存储当前节点指定下一个节点的保存信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_process_oa_deal
-- ----------------------------
DROP TABLE IF EXISTS `flow_process_oa_deal`;
CREATE TABLE `flow_process_oa_deal`  (
  `PROCESSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程实例ID',
  `NODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点ID',
  `SJTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体类型 1:用户,2:角色,3:投组,4:部门,5:机构,6:汇报线,7:参与人(发起人、上步处理人)\n            8: 共享角色(同机构、同部门)',
  `SJCODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '办理主体编号 参与人 共享角色是特殊编号  后续单独实现',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`NODEID`, `PROCESSID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'OA相关的指定办理主体信息表 在流程第一个节点指定后面节点的办理人' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_process_task
-- ----------------------------
DROP TABLE IF EXISTS `flow_process_task`;
CREATE TABLE `flow_process_task`  (
  `TASKID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务ID',
  `EXECUTIONID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '流程执行实例ID',
  `PROCESSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程实例ID',
  `CHILDPROCID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '记录子流程的实例ID 子流程实例执行结束或者终止时 查找当前流程实例是否存在相关任务，如果存在 唤醒相关任务 complete  id结构是 流程实例号_任务号',
  `DELEGATETASKID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '委托任务ID',
  `NODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点ID',
  `NODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点名称',
  `NODESEQ` int NOT NULL COMMENT '节点序号 用来标识 节点顺序 后续用来找到第一个节点位置',
  `DEALSJ` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否指定了办理主体 没有指定主体时 任务可能是被签收 或者 还没分配人信息',
  `TASKSTATE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务状态 1 - 待处理 2 - 处理中 3 - 退回 4 - 撤回 5 - 委托中 6 - 委派完成  7 - 处理完成 8 - 丢弃 任务处理 1 2 5时 拼接维护_ 8 状态是并行驳回之类',
  `TASKSTATENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务状态中文名称',
  `TASKOWNER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务拥有人',
  `TASKASSIGN` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务签收人',
  `DEALOPT` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '办理操作 agree - 同意  reject - 驳回 disagree - 不同意/终止 revocation - 撤回 save - 保存 turnmanager - 转办 delegate - 委托 delete - 删除 ',
  `DEALMSG` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '办理意见',
  `STARTTIME` bigint NULL DEFAULT NULL COMMENT '任务开始时间',
  `DEALTIME` bigint NULL DEFAULT NULL COMMENT '任务结束时间',
  `NOTIFICATION` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '1' COMMENT '任务是否已通知 1 - 未通知 2 - 已通知',
  `APPONITNODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指定的节点ID',
  `PRENODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '上一步节点ID',
  `PRENODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '上一步节点名称',
  `PREUSERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '上一步办理人',
  `PAGEID` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点上挂在的表单ID',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1 - 暂时用作保存操作存储 当前用户的操作类型 3.0规范',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`TASKID`, `PROCESSID`) USING BTREE,
  INDEX `FLOWPROCESSTASK_PROCESSID`(`PROCESSID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程任务信息表 正在运行的流程任务信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_process_task_his
-- ----------------------------
DROP TABLE IF EXISTS `flow_process_task_his`;
CREATE TABLE `flow_process_task_his`  (
  `TASKID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务ID',
  `EXECUTIONID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程执行实例ID',
  `PROCESSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程实例ID',
  `CHILDPROCID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '记录子流程的实例ID 子流程实例执行结束或者终止时 查找当前流程实例是否存在相关任务，如果存在 唤醒相关任务 complete',
  `DELEGATETASKID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '委托任务ID',
  `NODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点ID',
  `NODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点名称',
  `NODESEQ` int NOT NULL COMMENT '节点序号 用来标识 节点顺序 后续用来找到第一个节点位置',
  `DEALSJ` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否指定了办理主体',
  `TASKSTATE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务状态 1 - 待处理 2 - 处理中 3 - 退回 4 - 撤回 5 - 委托中 6 - 委派完成  7 - 处理完成 8 - 丢弃 任务处理 1 2 5时 拼接维护_ 8 状态是并行驳回之类',
  `TASKSTATENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务状态中文名称',
  `TASKOWNER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务拥有人',
  `TASKASSIGN` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务签收人',
  `DEALOPT` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '办理操作 agree - 同意  reject - 驳回 disagree - 不同意/终止 revocation - 撤回 save - 保存 turnmanager - 转办 delegate - 委托',
  `DEALMSG` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '办理意见',
  `PRENODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '上一步节点ID',
  `PRENODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '上一步节点名称',
  `PREUSERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '上一步办理人',
  `PAGEID` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点上挂在的表单ID',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  `STARTTIME` bigint NULL DEFAULT NULL COMMENT '任务开始时间',
  `DEALTIME` bigint NULL DEFAULT NULL COMMENT '任务结束时间',
  `NOTIFICATION` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '1' COMMENT '任务是否已通知 1 - 未通知 2 - 已通知',
  `APPONITNODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指定的节点ID',
  PRIMARY KEY (`TASKID`, `PROCESSID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程任务历史信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_revocation_record
-- ----------------------------
DROP TABLE IF EXISTS `flow_revocation_record`;
CREATE TABLE `flow_revocation_record`  (
  `id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `processid` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `businesskey` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `businessno` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `revocation_reason` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `tm_creater` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `tm_createtime` timestamp(6) NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_sublicense
-- ----------------------------
DROP TABLE IF EXISTS `flow_sublicense`;
CREATE TABLE `flow_sublicense`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '转授权ID',
  `AUTHORIZED_NO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '转授权流水',
  `AUTHORIZED_USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '授权人',
  `BE_AUTHORIZED_USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '被授权人',
  `AUTHORIZED_STARTDATE` date NOT NULL COMMENT '授权开始时间',
  `AUTHORIZED_ENDDATE` date NOT NULL COMMENT '授权结束时间',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'E' COMMENT '授权状态 E 未回收 D 已回收',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程转授权' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_sublicense_detail
-- ----------------------------
DROP TABLE IF EXISTS `flow_sublicense_detail`;
CREATE TABLE `flow_sublicense_detail`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `AUTHORIZED_NO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '转授权流水',
  `BE_AUTHORIZED_USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '被授权人',
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署ID',
  `NODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点ID',
  `AUTHORIZED_STARTDATE` date NOT NULL COMMENT '授权开始时间',
  `AUTHORIZED_ENDDATE` date NOT NULL COMMENT '授权结束时间',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'E' COMMENT '授权状态 E生效中  D已回收',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注字段2',
  `FIELD3` decimal(15, 6) NULL DEFAULT NULL COMMENT '备注字段3',
  PRIMARY KEY (`ID`) USING BTREE,
  INDEX `IDX_SUBLICENSE`(`DEPMID` ASC, `NODEID` ASC, `AUTHORIZED_STARTDATE` ASC, `AUTHORIZED_ENDDATE` ASC, `EFFECTFLAG` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程转授权详细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flow_task_countersign
-- ----------------------------
DROP TABLE IF EXISTS `flow_task_countersign`;
CREATE TABLE `flow_task_countersign`  (
  `DEPMID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程部署ID',
  `PROCDEFID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流程定义ID',
  `NODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点ID',
  `DEALOPT` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '审批项',
  `TARGETNODENM` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '目标节点名称',
  `TARGETNODEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目标节点id',
  `POLLTYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '投票票数类型 confirm - 确认 ratio  - 比例',
  `POLLNUM` float NULL DEFAULT NULL COMMENT '投票票数',
  `NPNUMTYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '投票人数类型 confirm - 确认 ratio  - 比例',
  `NPNUM` float NULL DEFAULT NULL COMMENT '投票人数',
  PRIMARY KEY (`DEPMID`, `NODEID`, `DEALOPT`, `TARGETNODEID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流程会签节点审批项配置表(第一个人可以出现不同意选项 直接到流程终止)' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flw_channel_definition
-- ----------------------------
DROP TABLE IF EXISTS `flw_channel_definition`;
CREATE TABLE `flw_channel_definition`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `VERSION_` int NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_TIME_` datetime(3) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `ACT_IDX_CHANNEL_DEF_UNIQ`(`KEY_` ASC, `VERSION_` ASC, `TENANT_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flw_ev_databasechangelog
-- ----------------------------
DROP TABLE IF EXISTS `flw_ev_databasechangelog`;
CREATE TABLE `flw_ev_databasechangelog`  (
  `ID` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `AUTHOR` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FILENAME` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `DATEEXECUTED` datetime NOT NULL,
  `ORDEREXECUTED` int NOT NULL,
  `EXECTYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `MD5SUM` varchar(35) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `COMMENTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TAG` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LIQUIBASE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTEXTS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LABELS` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flw_ev_databasechangeloglock
-- ----------------------------
DROP TABLE IF EXISTS `flw_ev_databasechangeloglock`;
CREATE TABLE `flw_ev_databasechangeloglock`  (
  `ID` int NOT NULL,
  `LOCKED` bit(1) NOT NULL,
  `LOCKGRANTED` datetime NULL DEFAULT NULL,
  `LOCKEDBY` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flw_event_definition
-- ----------------------------
DROP TABLE IF EXISTS `flw_event_definition`;
CREATE TABLE `flw_event_definition`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `VERSION_` int NULL DEFAULT NULL,
  `KEY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCRIPTION_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE,
  UNIQUE INDEX `ACT_IDX_EVENT_DEF_UNIQ`(`KEY_` ASC, `VERSION_` ASC, `TENANT_ID_` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flw_event_deployment
-- ----------------------------
DROP TABLE IF EXISTS `flw_event_deployment`;
CREATE TABLE `flw_event_deployment`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CATEGORY_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOY_TIME_` datetime(3) NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARENT_DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flw_event_resource
-- ----------------------------
DROP TABLE IF EXISTS `flw_event_resource`;
CREATE TABLE `flw_event_resource`  (
  `ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEPLOYMENT_ID_` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `RESOURCE_BYTES_` longblob NULL,
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flw_ru_batch
-- ----------------------------
DROP TABLE IF EXISTS `flw_ru_batch`;
CREATE TABLE `flw_ru_batch`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `TYPE_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `SEARCH_KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SEARCH_KEY2_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` datetime(3) NOT NULL,
  `COMPLETE_TIME_` datetime(3) NULL DEFAULT NULL,
  `STATUS_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `BATCH_DOC_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for flw_ru_batch_part
-- ----------------------------
DROP TABLE IF EXISTS `flw_ru_batch_part`;
CREATE TABLE `flw_ru_batch_part`  (
  `ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REV_` int NULL DEFAULT NULL,
  `BATCH_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TYPE_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `SCOPE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SUB_SCOPE_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SCOPE_TYPE_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SEARCH_KEY_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SEARCH_KEY2_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME_` datetime(3) NOT NULL,
  `COMPLETE_TIME_` datetime(3) NULL DEFAULT NULL,
  `STATUS_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `RESULT_DOC_ID_` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `TENANT_ID_` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '',
  PRIMARY KEY (`ID_`) USING BTREE,
  INDEX `FLW_IDX_BATCH_PART`(`BATCH_ID_` ASC) USING BTREE,
  CONSTRAINT `FLW_FK_BATCH_PART_PARENT` FOREIGN KEY (`BATCH_ID_`) REFERENCES `flw_ru_batch` (`ID_`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for inf_vjk_wbfk_zqxxb
-- ----------------------------
DROP TABLE IF EXISTS `inf_vjk_wbfk_zqxxb`;
CREATE TABLE `inf_vjk_wbfk_zqxxb`  (
  `VC_SCDM` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '市场代码',
  `VC_NBZQDM` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '证券代码',
  `VC_ZQMC` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '证券名称',
  `L_SCLB` decimal(4, 0) NULL DEFAULT NULL COMMENT '市场类别',
  `L_SCLBMX` decimal(4, 0) NULL DEFAULT NULL COMMENT '市场类别明细',
  `L_ZQLB` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '证券类别',
  `L_ZQLBMX1` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '证券分类',
  `L_ZQLBMX9` decimal(4, 0) NULL DEFAULT NULL COMMENT '证券类别明细',
  `EN_NLL` decimal(19, 12) NULL DEFAULT NULL COMMENT '年利率',
  `EN_LXSL` decimal(11, 6) NULL DEFAULT NULL COMMENT '利息税率',
  `L_LXJSFF` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '利息计算方法',
  `EN_MGMZ` decimal(19, 8) NULL DEFAULT NULL COMMENT '每张面值',
  `EN_FXJG` decimal(19, 12) NULL DEFAULT NULL COMMENT '发行价格',
  `D_QXR` decimal(30, 14) NULL DEFAULT NULL COMMENT '起息日',
  `D_DQR` decimal(30, 14) NULL DEFAULT NULL COMMENT '到期日',
  `L_FXFS` decimal(4, 0) NULL DEFAULT NULL COMMENT '付息方式',
  `L_FXPL` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '付息频率',
  `L_ZQLBMX2` decimal(4, 0) NULL DEFAULT NULL COMMENT '证券类别明细2',
  `L_SYLB` decimal(4, 0) NULL DEFAULT NULL COMMENT '理财产品收益类别',
  `L_HGTS` decimal(5, 0) NULL DEFAULT NULL COMMENT '回购天数',
  `VC_HQBZ` decimal(4, 0) NULL DEFAULT NULL COMMENT '含权标志',
  `L_DLFL` decimal(1, 0) NULL DEFAULT NULL COMMENT '单利复利',
  `C_QJJJ` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '全价净价标志',
  `L_JSJG` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '结算机构',
  `L_SFJRJG` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '是否为金融机构',
  `D_QYSXR` decimal(8, 0) NULL DEFAULT NULL COMMENT '含权日期',
  `EN_HYCS` decimal(19, 2) NULL DEFAULT NULL COMMENT '合约乘数',
  `L_DBBZ` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '担保标志',
  `L_ZGB` decimal(19, 4) NULL DEFAULT NULL COMMENT '总股本',
  `L_HBFS` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '还本方式',
  `F_ZQLBMX1` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '估值 6 证券类别扩展属性 1',
  `F_ZQLBMX2` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '估值 6 证券类别扩展属性 2',
  `VC_JSBZ` varchar(3) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '结算币种',
  `VC_TZDM` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '投资代码（O32 用）',
  `ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '计数',
  `VC_SSHY` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '所属行业',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '估值-证券信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for info_dwd_prd_acc_sig
-- ----------------------------
DROP TABLE IF EXISTS `info_dwd_prd_acc_sig`;
CREATE TABLE `info_dwd_prd_acc_sig`  (
  `PORT_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '产品代码',
  `CHG_STRT_DATE` date NULL DEFAULT NULL COMMENT '修改开始日',
  `IS_CHG` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否修改',
  `P_DT` date NOT NULL COMMENT '记录日期',
  `IMPORTTIME` datetime NULL DEFAULT NULL COMMENT '导入时间',
  PRIMARY KEY (`PORT_ID`, `P_DT`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '帐务信号表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ins_access_doc
-- ----------------------------
DROP TABLE IF EXISTS `ins_access_doc`;
CREATE TABLE `ins_access_doc`  (
  `ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '编码',
  `EVENT_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件编码',
  `INS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构代码',
  `INS_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构名称',
  `VALID_DATE` date NULL DEFAULT NULL COMMENT '日期',
  `ACC_ROLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '准入角色',
  `OPERATOR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '操作人',
  `EVENT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件',
  `OPERATE_DATE` date NOT NULL COMMENT '操作日期',
  `REMARK` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  `PRIMARY_KEY_ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  PRIMARY KEY (`PRIMARY_KEY_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '机构相关材料信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ins_information
-- ----------------------------
DROP TABLE IF EXISTS `ins_information`;
CREATE TABLE `ins_information`  (
  `INS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构代码',
  `INS_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构名称',
  `INS_ABBR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构简称',
  `VALID_DATE` date NOT NULL COMMENT '生效时间',
  `INVALID_DATE` date NOT NULL COMMENT '失效时间',
  `SHARE_HOLDER` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '控股股东',
  `FOUND_DATE` date NOT NULL COMMENT '成立日期',
  `REG_CAPITAL` decimal(30, 8) NULL DEFAULT NULL COMMENT '注册资本',
  `PAI_CAPITAL` decimal(30, 8) NULL DEFAULT NULL COMMENT '实缴资本',
  `BIZ_TERM` decimal(10, 2) NULL DEFAULT NULL COMMENT '营业期限',
  `SOCIAL_CREDIT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '统一社会信用代码',
  `BIZ_SCOPE` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '经营范围',
  `COMP_INTRO` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '合作机构情况简介',
  `INS_HIS_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '曾用名',
  `INS_ORG_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构组织代码',
  `IS_LIST` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否上市',
  `INS_TYPE1` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构一级分类',
  `INS_TYPE2` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构二级分类',
  `INS_STATUS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构存续状态',
  `COP_BUSINESS` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '拟开展合作业务',
  `REMARK` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `COMMIT_EXPRESSION` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '承诺表述',
  `CON_RATIO` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '出资信息',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '机构基本信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ins_limit_manage
-- ----------------------------
DROP TABLE IF EXISTS `ins_limit_manage`;
CREATE TABLE `ins_limit_manage`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `INS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构代码',
  `INS_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构名称',
  `INS_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构类型',
  `INS_SERVICE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务机构类型',
  `DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '部门',
  `VALID_DATE` date NOT NULL COMMENT '额度生效日',
  `INVALID_DATE` date NOT NULL COMMENT '额度失效日',
  `LIMIT` decimal(30, 8) NOT NULL COMMENT '额度',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '机构限额管理' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ins_list_status
-- ----------------------------
DROP TABLE IF EXISTS `ins_list_status`;
CREATE TABLE `ins_list_status`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `GROUP_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名单代码',
  `INS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构代码',
  `INS_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构名称',
  `SOCIAL_CREDIT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '统一社会信用代码',
  `VALID_DATE` date NULL DEFAULT NULL COMMENT '生效时间',
  `ACC_ROLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '准入角色',
  `ACC_STATUS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '准入状态',
  `REMARK` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `ACC_INITIATOR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '准入发起人',
  `ACC_INITIATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '准入发起部门',
  `ACC_INITIATE_DATE` date NULL DEFAULT NULL COMMENT '准入发起日期',
  `REPORT_DATE` date NULL DEFAULT NULL COMMENT '报备日期',
  `EFFECTIVE_DATE` date NULL DEFAULT NULL COMMENT '白名单生效日期',
  `LIMIT_DATE` date NULL DEFAULT NULL COMMENT '限制日期',
  `EXIT_DATE` date NULL DEFAULT NULL COMMENT '退出日期',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '机构白名单状态信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ins_list_status_detail
-- ----------------------------
DROP TABLE IF EXISTS `ins_list_status_detail`;
CREATE TABLE `ins_list_status_detail`  (
  `PRIMARY_KEY_ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '编码',
  `EVENT_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件编码',
  `INS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构代码',
  `INS_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构名称',
  `VALID_DATE` date NULL DEFAULT NULL COMMENT '日期',
  `ACC_ROLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '准入角色',
  `OPERATOR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '操作人',
  `EVENT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件',
  `OPERATE_DATE` date NOT NULL COMMENT '操作日期',
  `REMARK` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  PRIMARY KEY (`PRIMARY_KEY_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '机构事件详情' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ins_public_sentiment
-- ----------------------------
DROP TABLE IF EXISTS `ins_public_sentiment`;
CREATE TABLE `ins_public_sentiment`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `NEWS_CODE` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '新闻编码',
  `PUBLISHDATE` date NOT NULL COMMENT '发布日期',
  `NEWS_TITLE` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '新闻标题',
  `INS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构代码',
  `INS_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构名称',
  `INS_ABBR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构简称',
  `NEWS_TYPE_ONE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '负面信息大类',
  `NEWS_TYPE_TWO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '负面信息二级分类',
  `IMP_GRADE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '重要性',
  `INFO_SOURCE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '信息来源',
  `DATASOURCE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据来源',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '舆情信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ins_public_sentiment_record
-- ----------------------------
DROP TABLE IF EXISTS `ins_public_sentiment_record`;
CREATE TABLE `ins_public_sentiment_record`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `MONITORING_DATE` date NOT NULL COMMENT '监测日期',
  `NEWS_CODE` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '新闻编码',
  `INS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构代码',
  `INS_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构名称',
  `INS_ABBR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构简称',
  `NEWS_TYPE_ONE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '负面信息大类',
  `NEWS_TYPE_TWO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '负面信息二级分类',
  `NEWS_TITLE` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '新闻标题',
  `NEWS_INFOMATION` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '负面信息内容',
  `INITIATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '发起部门',
  `INITIATOR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '发起人',
  `INITIATE_SUGGESTION` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '发起部门建议',
  `SUGGESTION_DESC` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '建议说明',
  `REMIND_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '提示部门',
  `IS_READ` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否已阅',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '舆情监控日志' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for invest_pool_list_log
-- ----------------------------
DROP TABLE IF EXISTS `invest_pool_list_log`;
CREATE TABLE `invest_pool_list_log`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `GROUP_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '同业组代码',
  `OP_DATE` datetime NOT NULL COMMENT '操作日期',
  `SEC_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '资产名称',
  `SEC_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '资产代码',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '操作方式，手工、批量',
  `OPERATE_PS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '操作方向，移入、移出、不变',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '投资池明细操作履历' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_batch_cluster_listener
-- ----------------------------
DROP TABLE IF EXISTS `jxd_batch_cluster_listener`;
CREATE TABLE `jxd_batch_cluster_listener`  (
  `ORDER_NUM` int NOT NULL AUTO_INCREMENT COMMENT '优先级',
  `SERVER_HOST_PORT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '监听服务域名端口',
  `SYS_CODE` varchar(10) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '系统编码',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `CUSTODY_FLAG` tinyint(1) NULL DEFAULT 0,
  PRIMARY KEY (`ORDER_NUM`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 673 CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理调度集群监控' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_batch_jobs
-- ----------------------------
DROP TABLE IF EXISTS `jxd_batch_jobs`;
CREATE TABLE `jxd_batch_jobs`  (
  `JOBID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务编号',
  `JOB_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务名称',
  `JOB_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '批处理任务类型',
  `JOB_API` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务执行API',
  `JOB_PRI` int NULL DEFAULT NULL COMMENT '任务执行优先级',
  `JOB_PERIOD` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务执行周期',
  `FAILED_SELECT` tinyint NULL DEFAULT NULL COMMENT '任务失败后的选择  0: 停止 1:继续按照优先级执行下一个任务',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `JOB_ADDRESS` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务地址',
  `JOB_PARAMS` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '任务参数',
  `JOB_START_DATE` datetime NULL DEFAULT NULL COMMENT '任务生效日期',
  `JOB_END_DATE` datetime NULL DEFAULT NULL COMMENT '任务失效日期',
  `JOB_DISABLE` tinyint(1) NULL DEFAULT NULL COMMENT '任务是否禁用 0：禁用 1：使用',
  `JOB_DESC` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务描述',
  `JOB_GRP_PARAMS` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '任务参数',
  `JOB_PARAMS_KEYS` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务参数',
  `ACTIVE_FLAG` decimal(1, 0) NULL DEFAULT 1 COMMENT '是否激活',
  `FAILED_RETRY_TIMES` int NULL DEFAULT 0 COMMENT '失败重试次数',
  PRIMARY KEY (`JOBID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务监控表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_batch_jobs_exec
-- ----------------------------
DROP TABLE IF EXISTS `jxd_batch_jobs_exec`;
CREATE TABLE `jxd_batch_jobs_exec`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序号',
  `SYSTEM_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '系统编号',
  `JOB_GROUP_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组',
  `PROD_GRP_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '组合集',
  `START_DATE` datetime NULL DEFAULT NULL COMMENT '批处理任务启动开始日期',
  `END_DATE` datetime NULL DEFAULT NULL COMMENT '批处理任务启动截止日期',
  `DETAIL_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '批处理任务组执行名称',
  `OTHER_PARAM1` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数1',
  `OTHER_PARAM2` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数2',
  `OTHER_PARAM3` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数3',
  `OTHER_PARAM4` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数4',
  `OTHER_PARAM5` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数5',
  `STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `OPT_TYPE` varchar(6) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '操作类型 auto 自动 manual 手动',
  `EFFECT_DATE` datetime NULL DEFAULT NULL COMMENT '生效日期',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理组合集' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_batch_jobs_exec_day
-- ----------------------------
DROP TABLE IF EXISTS `jxd_batch_jobs_exec_day`;
CREATE TABLE `jxd_batch_jobs_exec_day`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序号',
  `EXE_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '执行序号|JXD_BATCH_JOBS_EXEC',
  `PARAM_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数',
  `EXE_DATE` datetime NULL DEFAULT NULL COMMENT '执行日期',
  `JOB_INSTANCE_ID` bigint NULL DEFAULT NULL COMMENT '任务实例编号',
  `STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '状态',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '部门',
  `JOBID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务编号',
  `JOB_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务名称',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '单日批处理执行信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_batch_jobs_plan
-- ----------------------------
DROP TABLE IF EXISTS `jxd_batch_jobs_plan`;
CREATE TABLE `jxd_batch_jobs_plan`  (
  `JOB_PLAN_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '任务计划编号',
  `JOB_PLAN_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '任务计划名称',
  `JOB_PLAN_DEC` varchar(50) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '任务计划描述',
  `JOB_PLAN_PRI` int NULL DEFAULT NULL COMMENT '任务计划优先级',
  `JOB_PLAN_START_DATE` datetime NULL DEFAULT NULL COMMENT '任务计划开始日期',
  `JOB_PLAN_END_DATE` datetime NULL DEFAULT NULL COMMENT '任务计划结束日期',
  `JOB_PLAN_PERIOD` varchar(50) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '任务计划执行周期',
  `JOB_PLAN_TIME` varchar(50) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '任务计划执行时间',
  `JOB_PLAN_DISABLE` tinyint NULL DEFAULT NULL COMMENT '任务计划是否禁用  0: 是 1：否',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `GRP_TYPE` varchar(2) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT '01' COMMENT '任务组类型。正式/临时',
  `ACTIVE_FLAG` decimal(1, 0) NULL DEFAULT 1 COMMENT '是否激活',
  `JOB_PLAN_PARAMS` varchar(500) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '任务计划预设参数',
  `CLASS_GRP` varchar(20) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT '00' COMMENT '任务组所属分类',
  PRIMARY KEY (`JOB_PLAN_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_general_ci COMMENT = '批处理任务计划' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_batch_jobs_plan_map
-- ----------------------------
DROP TABLE IF EXISTS `jxd_batch_jobs_plan_map`;
CREATE TABLE `jxd_batch_jobs_plan_map`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序列号',
  `JOB_PLAN_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务计划编号',
  `JOBID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务编号',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务计划/任务关系表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_batch_jobs_valid
-- ----------------------------
DROP TABLE IF EXISTS `jxd_batch_jobs_valid`;
CREATE TABLE `jxd_batch_jobs_valid`  (
  `VALID_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `VALID_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '校验描述',
  `VALID_SQL` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '校验SQL',
  `VALID_TYPE` varchar(8) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '规则类型',
  `VALID_FEQ` varchar(8) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '检查频率',
  `VALID_GRADE` varchar(8) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '问题等级',
  `ACTIVE_FLAG` decimal(1, 0) NULL DEFAULT 1 COMMENT '是否启用',
  `DATA_SOURCE_NAME` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据源名称',
  `DATA_SOURCE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据源ID',
  PRIMARY KEY (`VALID_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '任务校验配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_bld_ts
-- ----------------------------
DROP TABLE IF EXISTS `jxd_bld_ts`;
CREATE TABLE `jxd_bld_ts`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序号',
  `SYS_CODE` varchar(10) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '系统编号',
  `LEVEL_NO` int NULL DEFAULT 0 COMMENT '层级',
  `SOURCE_SYS` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '源系统',
  `SOURCE_SYS_CN` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '源系统中文名',
  `SOURCE_TABLE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '源表',
  `SOURCE_TABLE_CN` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '源表中文名',
  `SOURCE_COL` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '源字段',
  `SOURCE_COL_CN` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '源字段中文名',
  `TARGET_SYS` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '目标系统',
  `TARGET_SYS_CN` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '目标系统中文名',
  `TARGET_TABLE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '目标表',
  `TARGET_TABLE_CN` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '目标表中文名',
  `TARGET_COL` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '目标字段',
  `TARGET_COL_CN` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '目标字段中文名',
  `JOB_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务类型',
  `JOB_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务编号',
  `JOB_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `JOB_CAL_MTD` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '任务算法描述',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '导入方式',
  `INPUT_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '导入用户',
  `MANUAL_FLAG` tinyint(1) NULL DEFAULT 0,
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据中台--任务组运行' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_data_file_tpl
-- ----------------------------
DROP TABLE IF EXISTS `jxd_data_file_tpl`;
CREATE TABLE `jxd_data_file_tpl`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序号',
  `FILE_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '文件名',
  `FILE_DESC` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '文件描述',
  `FILE_TPL_PATH` varchar(500) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '文件模板地址',
  `FILE_UPLOAD_PATH` varchar(500) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '文件上传路径',
  `JOB_GRP_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务编号文件上传路径',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据文件管理' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_data_source
-- ----------------------------
DROP TABLE IF EXISTS `jxd_data_source`;
CREATE TABLE `jxd_data_source`  (
  `DATA_SOURCE_ID` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '数据源ID',
  `DATA_SOURCE_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '数据源名称',
  `DATA_SOURCE_TYPE` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据源类型  数据库/文件/FTP下载/MQ/SFTP上传',
  `FILE_TYPE` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据类型 Mysql/Oracle/DBF/TXT/EXCEL/CSV/XML',
  `DATA_SOURCE_ADDRESS` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据源地址/文件地址',
  `ACTIVE_FLAG` decimal(1, 0) NULL DEFAULT 1 COMMENT '是否激活',
  `SOURCE_TYPE` varchar(3) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT 'ods' COMMENT '数据管道类型',
  PRIMARY KEY (`DATA_SOURCE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据源监控' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_data_ware_info
-- ----------------------------
DROP TABLE IF EXISTS `jxd_data_ware_info`;
CREATE TABLE `jxd_data_ware_info`  (
  `DATA_WARE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '编号',
  `DATA_SHEET_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '表名称',
  `DATA_SHEET_DESC` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '表描述',
  `LAST_UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '最近更新时间',
  `DATA_SHEET_TYPE` tinyint(1) NULL DEFAULT 1 COMMENT '表类型  1：数据仓库表  2：数据标签表',
  PRIMARY KEY (`DATA_WARE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据仓库概览表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_datasource
-- ----------------------------
DROP TABLE IF EXISTS `jxd_datamodel_datasource`;
CREATE TABLE `jxd_datamodel_datasource`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `DATA_SOURCE_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据源名称',
  `DB_TYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据源类型',
  `DB_URL` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据源地址',
  `DATA_BASE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据库名称',
  `DB_USER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '账号',
  `db_pass_code` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `MAXCONNE` int NULL DEFAULT NULL COMMENT '最大连接',
  `MAXSHARE` int NULL DEFAULT NULL COMMENT '最大分享',
  `MINCACHE` int NULL DEFAULT NULL COMMENT '最小缓存',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_dubbo
-- ----------------------------
DROP TABLE IF EXISTS `jxd_datamodel_dubbo`;
CREATE TABLE `jxd_datamodel_dubbo`  (
  `MODEL_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `CLASS_INFO_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目录id',
  `MODEL_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模型名称',
  `MODEL_DESC` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模型名称',
  `IND_LEVEL` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '汇总结别',
  PRIMARY KEY (`MODEL_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_field
-- ----------------------------
DROP TABLE IF EXISTS `jxd_datamodel_field`;
CREATE TABLE `jxd_datamodel_field`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `FIELD_KEY` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段名称',
  `FIELD_ALIAS` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段别名',
  `FIELD_LABEL` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段值',
  `FIELD_TYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段类型',
  `FIELD_DESC` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段描述',
  `model_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `back_func` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `field_hide` tinyint(1) NULL DEFAULT NULL,
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_field_backup
-- ----------------------------
DROP TABLE IF EXISTS `jxd_datamodel_field_backup`;
CREATE TABLE `jxd_datamodel_field_backup`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `FIELD_KEY` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段名称',
  `FIELD_ALIAS` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段别名',
  `FIELD_LABEL` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段值',
  `FIELD_TYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段类型',
  `FIELD_DESC` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段描述',
  `model_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `back_func` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `field_hide` tinyint(1) NULL DEFAULT NULL,
  `operating_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `operating_time` datetime NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 53375 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_readinfo
-- ----------------------------
DROP TABLE IF EXISTS `jxd_datamodel_readinfo`;
CREATE TABLE `jxd_datamodel_readinfo`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `READINFO_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '读入id',
  `DATASOURCE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据源id',
  `DBTYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据库类型',
  `SQL` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'sql语句',
  `model_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_readinfo_backup
-- ----------------------------
DROP TABLE IF EXISTS `jxd_datamodel_readinfo_backup`;
CREATE TABLE `jxd_datamodel_readinfo_backup`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `READINFO_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '读入id',
  `DATASOURCE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据源id',
  `DBTYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据库类型',
  `SQL` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'sql语句',
  `model_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `operating_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `operating_time` datetime NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2254 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_single
-- ----------------------------
DROP TABLE IF EXISTS `jxd_datamodel_single`;
CREATE TABLE `jxd_datamodel_single`  (
  `MODEL_CODE` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `CLASS_INFO_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '目录id',
  `MODEL_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型名称',
  `IND_LEVEL` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '汇总结别',
  `MODEL_DESC` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型名称',
  `MODEL_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `READ_DB_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据源类型',
  `WRITE_DB_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '目标类型',
  `field_id` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `readinfo_id` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `writeinfo_id` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `params_id` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `is_append` tinyint(1) NULL DEFAULT 0,
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `bkcol` tinyint(1) NULL DEFAULT NULL,
  `is_bigdata_model` tinyint(1) NULL DEFAULT 0,
  PRIMARY KEY (`MODEL_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '单数据源模型表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_single_backup
-- ----------------------------
DROP TABLE IF EXISTS `jxd_datamodel_single_backup`;
CREATE TABLE `jxd_datamodel_single_backup`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `MODEL_CODE` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `CLASS_INFO_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '目录id',
  `MODEL_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型名称',
  `IND_LEVEL` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '汇总结别',
  `MODEL_DESC` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型名称',
  `MODEL_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `READ_DB_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据源类型',
  `WRITE_DB_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '目标类型',
  `field_id` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `readinfo_id` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `writeinfo_id` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `params_id` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型类型',
  `is_append` tinyint(1) NULL DEFAULT 0,
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `bkcol` tinyint(1) NULL DEFAULT NULL,
  `is_bigdata_model` tinyint(1) NULL DEFAULT 0,
  `operating_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `operating_time` datetime NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2242 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_writeinfo
-- ----------------------------
DROP TABLE IF EXISTS `jxd_datamodel_writeinfo`;
CREATE TABLE `jxd_datamodel_writeinfo`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `model_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DATASOURCE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据源id',
  `DBTYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据库类型',
  `TABLE_DICT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '写入json体',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_dmdubbo_field
-- ----------------------------
DROP TABLE IF EXISTS `jxd_dmdubbo_field`;
CREATE TABLE `jxd_dmdubbo_field`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `MODEL_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '复合模型id',
  `SINGLE_MODEL_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '单源模型id',
  `FIELD_KEY` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段名称',
  `FIELD_ALIAS` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段别名',
  `FIELD_LABEL` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段值',
  `FIELD_TYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段类型',
  `FIELD_DESC` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段描述',
  `field_hide` tinyint(1) NULL DEFAULT 0,
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_dubmodel_params
-- ----------------------------
DROP TABLE IF EXISTS `jxd_dubmodel_params`;
CREATE TABLE `jxd_dubmodel_params`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `MODEL_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '复合模型id',
  `PARAM_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数名',
  `PARAM_TYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数名',
  `PARAM_DESC` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数描述',
  `CALC_METHOD` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '比较方法',
  `FIELD_NAME` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关联字段',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_field_dict
-- ----------------------------
DROP TABLE IF EXISTS `jxd_field_dict`;
CREATE TABLE `jxd_field_dict`  (
  `TABLECODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '表名称代码',
  `FIELDCODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '表字段代码',
  `FIELDNAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '表字段名称',
  `DICTCODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '数据字典代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `RULETYPE` varchar(2) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '01' COMMENT '规则类型',
  PRIMARY KEY (`TABLECODE`, `FIELDCODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '表字段字典匹配关系' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_interfacelog
-- ----------------------------
DROP TABLE IF EXISTS `jxd_interfacelog`;
CREATE TABLE `jxd_interfacelog`  (
  `seq_no` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `curstatus` int NULL DEFAULT NULL COMMENT '状态',
  `update_num` int NULL DEFAULT NULL COMMENT '更新数',
  `endtime` timestamp NOT NULL COMMENT '结束时间',
  `errormsg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '错误消息',
  `exeuser` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `delete_num` int NULL DEFAULT NULL COMMENT '删除数',
  `resultflag` bigint NULL DEFAULT 0 COMMENT '是否成功',
  `sourceid` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `starttime` timestamp NULL DEFAULT NULL COMMENT '开始时间',
  `insert_num` int NULL DEFAULT NULL COMMENT '插入数',
  `outparams` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '输出参数',
  `recordinfo` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '适配器执行记录信息',
  `instance_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `read_num` bigint NULL DEFAULT NULL COMMENT '查询数',
  `ignore_num` bigint NULL DEFAULT NULL COMMENT '忽略数',
  `job_id` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `classify` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类',
  `req_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '接收消息',
  PRIMARY KEY (`seq_no`, `endtime`) USING BTREE,
  INDEX `idx_classify_start_end`(`classify` ASC, `starttime` DESC, `endtime` DESC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 540401 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic PARTITION BY RANGE (unix_timestamp(`endtime`))
PARTITIONS 9
(PARTITION `jxd_interfacelog_2022` VALUES LESS THAN (1640966400) ENGINE = InnoDB MAX_ROWS = 0 MIN_ROWS = 0 ,
PARTITION `jxd_interfacelog_2023` VALUES LESS THAN (1672502400) ENGINE = InnoDB MAX_ROWS = 0 MIN_ROWS = 0 ,
PARTITION `jxd_interfacelog_2024` VALUES LESS THAN (1704038400) ENGINE = InnoDB MAX_ROWS = 0 MIN_ROWS = 0 ,
PARTITION `jxd_interfacelog_2025` VALUES LESS THAN (1735660800) ENGINE = InnoDB MAX_ROWS = 0 MIN_ROWS = 0 ,
PARTITION `jxd_interfacelog_2026` VALUES LESS THAN (1767196800) ENGINE = InnoDB MAX_ROWS = 0 MIN_ROWS = 0 ,
PARTITION `jxd_interfacelog_2027` VALUES LESS THAN (1798732800) ENGINE = InnoDB MAX_ROWS = 0 MIN_ROWS = 0 ,
PARTITION `jxd_interfacelog_2028` VALUES LESS THAN (1830268800) ENGINE = InnoDB MAX_ROWS = 0 MIN_ROWS = 0 ,
PARTITION `jxd_interfacelog_2029` VALUES LESS THAN (1861891200) ENGINE = InnoDB MAX_ROWS = 0 MIN_ROWS = 0 ,
PARTITION `jxd_interfacelog_2030` VALUES LESS THAN (1893427200) ENGINE = InnoDB MAX_ROWS = 0 MIN_ROWS = 0 )
;

-- ----------------------------
-- Table structure for jxd_interfacesource
-- ----------------------------
DROP TABLE IF EXISTS `jxd_interfacesource`;
CREATE TABLE `jxd_interfacesource`  (
  `sourceid` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '唯一主键',
  `ACTIVESTATUS` tinyint(1) NULL DEFAULT 1 COMMENT '是否可用',
  `DBSQL` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '上游取数SQL',
  `DEPENDENCY` int NULL DEFAULT 0 COMMENT '导入依赖，父级适配器编号',
  `FILENAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '文件名',
  `FILETYPE` int NULL DEFAULT NULL COMMENT '文件类型',
  `FILEPATH` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '文件路径',
  `SOURCEDESC` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '适配器描述',
  `SOURCENAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '适配器名称',
  `TABLENAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '表名',
  `TARGEDBTABLE` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '导入表表名',
  `OUTFILEPATH` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '导出文件路径',
  `OUTFILENAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '导出文件名',
  `OUTFILETYPE` tinyint NULL DEFAULT 0 COMMENT '导出文件类型',
  `ORDER_NUM` smallint NULL DEFAULT 0,
  `DATA_SOURCE_ADDRESS` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据源地址',
  `DATA_SOURCE_ID` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据源编号',
  `CHANNELTYPE` int NULL DEFAULT 0 COMMENT '管道类型',
  PRIMARY KEY (`sourceid`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '适配器基础配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_jobs_cron
-- ----------------------------
DROP TABLE IF EXISTS `jxd_jobs_cron`;
CREATE TABLE `jxd_jobs_cron`  (
  `CRON_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键ID',
  `CRON_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务名称',
  `CRON_EXP` varchar(300) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务执行表达式',
  `STARTTIME` datetime NULL DEFAULT NULL COMMENT '首次执行开始时间',
  `ENDTIME` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `ACTIVE_FLAG` decimal(1, 0) NULL DEFAULT 1 COMMENT '是否激活',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  PRIMARY KEY (`CRON_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '任务执行计划' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_jobs_cron_grp_map
-- ----------------------------
DROP TABLE IF EXISTS `jxd_jobs_cron_grp_map`;
CREATE TABLE `jxd_jobs_cron_grp_map`  (
  `CRON_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '执行计划编号',
  `GRP_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组编号',
  PRIMARY KEY (`CRON_ID`, `GRP_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '任务执行计划' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_jobs_dis_detail
-- ----------------------------
DROP TABLE IF EXISTS `jxd_jobs_dis_detail`;
CREATE TABLE `jxd_jobs_dis_detail`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序号',
  `JOB_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务编号',
  `GRP_INSTANCE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务组运行编号',
  `JOB_INSTANCE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务运行编号',
  `JOB_PARAMS` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '任务参数',
  `EXE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '用户',
  `JOB_STATUS` varchar(5) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '状态',
  `ORDER_NUM` int NULL DEFAULT 0 COMMENT '优先级',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `END_TIME` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `JOB_MSG` mediumtext CHARACTER SET utf8 COLLATE utf8_bin NULL,
  `EXE_DATE` date NULL DEFAULT '2021-01-01' COMMENT '任务执行日',
  `EXE_SRV_URL` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务执行服务器地址',
  `EXECUTED_TIMES` int NULL DEFAULT 0 COMMENT '执行次数',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据中台--任务运行明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_jobs_dis_grp
-- ----------------------------
DROP TABLE IF EXISTS `jxd_jobs_dis_grp`;
CREATE TABLE `jxd_jobs_dis_grp`  (
  `GRP_INSTANCE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组运行编号',
  `GRP_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组编号',
  `JOB_GRP_PARAMS` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '任务参数',
  `EXE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '用户',
  `GRP_STATUS` varchar(5) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '状态',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `END_TIME` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `GRP_ORDER_NUM` int NULL DEFAULT 0 COMMENT '任务组优先级',
  `START_DATE` date NULL DEFAULT '2021-01-01' COMMENT '任务开始日',
  `END_DATE` date NULL DEFAULT '2021-01-01' COMMENT '任务结束日',
  `IS_FORCE_RUN` int NULL DEFAULT 0 COMMENT '是否强制执行 0-否 1-是',
  `CLASS_GRP` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT '00' COMMENT '任务组所属分类',
  PRIMARY KEY (`GRP_INSTANCE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据中台--任务组运行' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_jobs_dis_inf
-- ----------------------------
DROP TABLE IF EXISTS `jxd_jobs_dis_inf`;
CREATE TABLE `jxd_jobs_dis_inf`  (
  `SEQ_NO` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `INF_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '接口名称',
  `JOB_URL` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务执行地址',
  `JOB_STATUS_URL` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务状态查询地址',
  `JOB_LIST_URL` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务列表查询地址',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `INF_DESC` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '接口描述',
  `JOB_STOP_URL` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务停止接口',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '批处理接口' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_jobs_dis_params
-- ----------------------------
DROP TABLE IF EXISTS `jxd_jobs_dis_params`;
CREATE TABLE `jxd_jobs_dis_params`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键ID',
  `PARAMS_KEY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数名',
  `PARAMS_KEY_CN` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数中文名',
  `PARAMS_TYPE` varchar(3) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数类型',
  `PARAMS_CALL_URL` varchar(500) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数值获取调用地址',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理调度参数' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_jobs_valid_map
-- ----------------------------
DROP TABLE IF EXISTS `jxd_jobs_valid_map`;
CREATE TABLE `jxd_jobs_valid_map`  (
  `JOB_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务表主键',
  `VALID_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '规则表主键',
  PRIMARY KEY (`JOB_ID`, `VALID_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '关键任务和校验规则表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_jobs_valid_result
-- ----------------------------
DROP TABLE IF EXISTS `jxd_jobs_valid_result`;
CREATE TABLE `jxd_jobs_valid_result`  (
  `VALID_INSTANCE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `VALID_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '规则外键',
  `JOBID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务编号',
  `JOB_INSTANCE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务编号',
  `VALID_COUNT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数量',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新日期',
  PRIMARY KEY (`VALID_INSTANCE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '校验结果表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_jobs_valid_result_detail
-- ----------------------------
DROP TABLE IF EXISTS `jxd_jobs_valid_result_detail`;
CREATE TABLE `jxd_jobs_valid_result_detail`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `VALID_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '规则外键',
  `VALID_INSTANCE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '校验结果外键',
  `RECORD_DATA` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '校验结果存储文本',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '校验结果详情表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_singlemodel_params
-- ----------------------------
DROP TABLE IF EXISTS `jxd_singlemodel_params`;
CREATE TABLE `jxd_singlemodel_params`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `model_code` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PARAM_DESC` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数描述',
  `PARAM_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数类型',
  `PARAM` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数名',
  `CRITERIA_LEFT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '左字段',
  `CALC_METHOD` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '比较自负',
  `DEFAULT_VALUE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '默认值',
  `must_not_empty` tinyint(1) NULL DEFAULT 0,
  PRIMARY KEY (`SEQ_NO`) USING BTREE,
  INDEX `dmodel_params_index1`(`model_code` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '单元参数表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_singlemodel_params_backup
-- ----------------------------
DROP TABLE IF EXISTS `jxd_singlemodel_params_backup`;
CREATE TABLE `jxd_singlemodel_params_backup`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `model_code` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PARAM_DESC` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数描述',
  `PARAM_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数类型',
  `PARAM` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数名',
  `CRITERIA_LEFT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '左字段',
  `CALC_METHOD` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '比较自负',
  `DEFAULT_VALUE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '默认值',
  `must_not_empty` tinyint(1) NULL DEFAULT 0,
  `operating_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `operating_time` datetime NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 8343 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxp_batch_run_coord
-- ----------------------------
DROP TABLE IF EXISTS `jxp_batch_run_coord`;
CREATE TABLE `jxp_batch_run_coord`  (
  `run_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `job_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `total` int NOT NULL DEFAULT 0,
  `done` int NOT NULL DEFAULT 0,
  `failed` int NOT NULL DEFAULT 0,
  `status` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'RUN',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`run_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxp_group_job
-- ----------------------------
DROP TABLE IF EXISTS `jxp_group_job`;
CREATE TABLE `jxp_group_job`  (
  `GROUP_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '并行任务组id',
  `TOTAL_TASK` int UNSIGNED NOT NULL COMMENT '计划的并行任务数',
  `IS_MERGED` tinyint NOT NULL DEFAULT 0 COMMENT '跑批临时表的数据是否已经合入正式表',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`GROUP_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '并行批处理主控制表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxp_job_log
-- ----------------------------
DROP TABLE IF EXISTS `jxp_job_log`;
CREATE TABLE `jxp_job_log`  (
  `JOB_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理编号',
  `JOB_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '批处理名称',
  `RUN_STATUS` varchar(10) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '运行状态',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `END_TIME` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `RECORDS` decimal(30, 0) NULL DEFAULT NULL COMMENT '更新记录数',
  `JOB_LOG` mediumtext CHARACTER SET utf8 COLLATE utf8_bin NULL,
  `JOB_KEY` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `JOB_GROUP_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '并行批处理任务组ID，对应jxp_group_job.GROUP_ID',
  PRIMARY KEY (`JOB_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = 'Python金融微服务批处理日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxp_job_riskbatch_log
-- ----------------------------
DROP TABLE IF EXISTS `jxp_job_riskbatch_log`;
CREATE TABLE `jxp_job_riskbatch_log`  (
  `JOB_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理编号',
  `JOB_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '批处理名称',
  `RUN_STATUS` varchar(10) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '运行状态',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `END_TIME` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `RECORDS` decimal(30, 0) NULL DEFAULT NULL COMMENT '更新记录数',
  `JOB_LOG` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '日志信息',
  PRIMARY KEY (`JOB_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '限额批处理日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_cron_job_cfg
-- ----------------------------
DROP TABLE IF EXISTS `jxu_cron_job_cfg`;
CREATE TABLE `jxu_cron_job_cfg`  (
  `ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键ID',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '系统代码',
  `CRONEXP` varchar(300) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务执行表达式',
  `STARTTIME` datetime NULL DEFAULT NULL COMMENT '首次执行开始时间',
  `HOLIDAYID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '节假日',
  `SERVICE_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `SERVICE_PARAMS` varchar(300) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `ENDTIME` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `NEXT_FIRE_TIME` datetime NULL DEFAULT NULL COMMENT '下次触发时间',
  `LAST_FIRE_TIME` datetime NULL DEFAULT NULL COMMENT '上次触发时间',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '自动任务配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_datadict
-- ----------------------------
DROP TABLE IF EXISTS `jxu_datadict`;
CREATE TABLE `jxu_datadict`  (
  `DICT_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '字典代码',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '系统代码',
  `DICT_CNNAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '字典中文名称',
  `DICT_DESC` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '字典描述',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  PRIMARY KEY (`DICT_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据字典主表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_datadict_list
-- ----------------------------
DROP TABLE IF EXISTS `jxu_datadict_list`;
CREATE TABLE `jxu_datadict_list`  (
  `DICT_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键ID',
  `DICT_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '字典代码',
  `ITEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '数据代码',
  `ITEM_VALUE` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数值',
  `ORDER_NO` int NOT NULL COMMENT '排列顺序',
  `DEFAULT_VALUE` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '默认值',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `ITEM_NAME` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '参数名',
  PRIMARY KEY (`DICT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据字典明细表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_holidayls
-- ----------------------------
DROP TABLE IF EXISTS `jxu_holidayls`;
CREATE TABLE `jxu_holidayls`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `HOLIDAYDATE` datetime NULL DEFAULT NULL COMMENT '日期',
  `HOLIDAYNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '节假日名称',
  `HOLIDAYSD` varchar(6) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '节假日',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '节假日列表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_msglog
-- ----------------------------
DROP TABLE IF EXISTS `jxu_msglog`;
CREATE TABLE `jxu_msglog`  (
  `LOGID` int NOT NULL AUTO_INCREMENT,
  `ERRORCODE` decimal(10, 0) NULL DEFAULT NULL COMMENT '消息执行失败编号 | 数据字典--错误编号 ',
  `ERRORINFO` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '消息执行失败后的错误信息 ',
  `LEDGERDATE` datetime NULL DEFAULT NULL COMMENT '做账日期',
  `MSG` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '消息内容',
  `OPERATIONTIME` datetime NULL DEFAULT NULL COMMENT '消息执行时间',
  `OPERATIONTYPE` decimal(10, 0) NULL DEFAULT NULL COMMENT '工作流中的操作步骤编号 | 数据字典--工作流步骤 ',
  `PORTFOLIO` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '投资组合系统编号,关联Portfolio_Hdr表的portfolio字段 ',
  `SOURCEID` decimal(10, 0) NULL DEFAULT NULL COMMENT '接口编号,通过哪个接口导入的消息 | 关联InterfaceSource表主键 ',
  `USERID` decimal(10, 0) NULL DEFAULT NULL COMMENT '用户编号 | 关联User表主键 ',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `ingore` tinyint(1) NULL DEFAULT 0,
  `status` tinyint(1) NULL DEFAULT 0,
  PRIMARY KEY (`LOGID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1453 CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_preverify
-- ----------------------------
DROP TABLE IF EXISTS `jxu_preverify`;
CREATE TABLE `jxu_preverify`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `MSGLOGID` decimal(10, 0) NULL DEFAULT NULL COMMENT '审核消息',
  `OPERATIONDATE` datetime NULL DEFAULT NULL COMMENT '操作时间',
  `PORTFOLIO` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '投资组合',
  `STATUS` decimal(10, 0) NULL DEFAULT NULL COMMENT '状态',
  `SUBMITTERID` decimal(10, 0) NULL DEFAULT NULL COMMENT '提交用户id',
  `VERIFYPERSONID` decimal(10, 0) NULL DEFAULT NULL COMMENT '审核人id',
  `VERIFYCONFIGID` decimal(10, 0) NULL DEFAULT NULL COMMENT '审核配置表ID',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '待审核列表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_roletype
-- ----------------------------
DROP TABLE IF EXISTS `jxu_roletype`;
CREATE TABLE `jxu_roletype`  (
  `RoleID` int NOT NULL AUTO_INCREMENT,
  `ROLENAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '角色名称',
  `ROLEURLPATH` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '角色配置路径',
  PRIMARY KEY (`RoleID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '适配器角色表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_roletyperolegroupmap
-- ----------------------------
DROP TABLE IF EXISTS `jxu_roletyperolegroupmap`;
CREATE TABLE `jxu_roletyperolegroupmap`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `GROUPID` decimal(10, 0) NULL DEFAULT NULL COMMENT '用户组',
  `ROLEID` decimal(10, 0) NULL DEFAULT NULL COMMENT '角色编号',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '角色用户组映射表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_seq_gen
-- ----------------------------
DROP TABLE IF EXISTS `jxu_seq_gen`;
CREATE TABLE `jxu_seq_gen`  (
  `SEQ_NO` bigint NOT NULL AUTO_INCREMENT COMMENT '唯一序列',
  `MARK_CODE` varchar(32) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '应用服务器地址',
  `PRI_BUS_CODE` varchar(32) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '业务主键代码',
  `STEP_LEN` int NULL DEFAULT NULL COMMENT '步长',
  `MAX_LEN` bigint NULL DEFAULT NULL COMMENT '最大值',
  PRIMARY KEY (`SEQ_NO`) USING BTREE,
  UNIQUE INDEX `MARK_CODE`(`MARK_CODE` ASC, `PRI_BUS_CODE` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 20813 CHARACTER SET = latin1 COLLATE = latin1_swedish_ci COMMENT = '分布式主键' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_sys_date
-- ----------------------------
DROP TABLE IF EXISTS `jxu_sys_date`;
CREATE TABLE `jxu_sys_date`  (
  `APP_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `APP_DATE` datetime NULL DEFAULT NULL COMMENT '系统平台日期',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`APP_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '系统平台日表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_userhispwd
-- ----------------------------
DROP TABLE IF EXISTS `jxu_userhispwd`;
CREATE TABLE `jxu_userhispwd`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `HISPWD` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '用户历史密码',
  `PWDDATE` datetime NULL DEFAULT NULL COMMENT '用户更改密码日期',
  `USERID` decimal(10, 0) NULL DEFAULT NULL COMMENT '用户id',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '用户密码修改历史表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_userloginhis
-- ----------------------------
DROP TABLE IF EXISTS `jxu_userloginhis`;
CREATE TABLE `jxu_userloginhis`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `LOGINADDRESS` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '登陆地址',
  `LOGINIP` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '登陆ip',
  `LOGINTIME` datetime NULL DEFAULT NULL COMMENT '登陆时间',
  `USERID` decimal(10, 0) NULL DEFAULT NULL COMMENT '登陆用户',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 7046 CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '登陆历史表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_useroprulemap
-- ----------------------------
DROP TABLE IF EXISTS `jxu_useroprulemap`;
CREATE TABLE `jxu_useroprulemap`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `OPERATIONROLE` decimal(10, 0) NULL DEFAULT NULL COMMENT '操作角色',
  `USERID` decimal(10, 0) NULL DEFAULT NULL COMMENT '用户id',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '用户角色映射表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_userrole
-- ----------------------------
DROP TABLE IF EXISTS `jxu_userrole`;
CREATE TABLE `jxu_userrole`  (
  `RoleID` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `ROLEDESC` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '角色描述',
  PRIMARY KEY (`RoleID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '用户角色表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_userrolegroup
-- ----------------------------
DROP TABLE IF EXISTS `jxu_userrolegroup`;
CREATE TABLE `jxu_userrolegroup`  (
  `GroupID` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `GROUPNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '用户组名称',
  PRIMARY KEY (`GroupID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '用户组' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_userrolegroupmap
-- ----------------------------
DROP TABLE IF EXISTS `jxu_userrolegroupmap`;
CREATE TABLE `jxu_userrolegroupmap`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `ROLEID` decimal(10, 0) NULL DEFAULT NULL COMMENT '角色id',
  `GROUPID` decimal(10, 0) NULL DEFAULT NULL COMMENT '用户组id',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '用户组角色映射表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_users
-- ----------------------------
DROP TABLE IF EXISTS `jxu_users`;
CREATE TABLE `jxu_users`  (
  `Userid` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新部门',
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建用户',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新用户',
  `EMAILADDRESS` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '邮箱地址',
  `LASTLOGINIP` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '最后一次登陆ip',
  `LASTLOGINTIME` datetime NULL DEFAULT NULL COMMENT '最后一次登陆时间',
  `LASTUPDATETIME` datetime NULL DEFAULT NULL COMMENT '最后一次更新时间',
  `PHONENUM` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '电话',
  `REALNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '真名',
  `USERNAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '用户名',
  `USERPWD` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '密码',
  `ROLEID` decimal(10, 0) NULL DEFAULT NULL COMMENT '角色id',
  `active` tinyint(1) NULL DEFAULT 0,
  PRIMARY KEY (`Userid`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '用户表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxu_verifyconfig
-- ----------------------------
DROP TABLE IF EXISTS `jxu_verifyconfig`;
CREATE TABLE `jxu_verifyconfig`  (
  `ID` int NOT NULL AUTO_INCREMENT,
  `CREATE_TIME` datetime NULL DEFAULT NULL,
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `CREATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `UPDATE_TIME` datetime NULL DEFAULT NULL,
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `MSGHEADER` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '消息头',
  `NAME` varchar(255) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '名称',
  `GROUPID` decimal(10, 0) NULL DEFAULT NULL COMMENT '用户组',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '审核配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_individ_asset_del
-- ----------------------------
DROP TABLE IF EXISTS `li_individ_asset_del`;
CREATE TABLE `li_individ_asset_del`  (
  `DEL_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '剔除编号',
  `PRT_BAG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合(包)代码',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标编号',
  `START_DATE` datetime NOT NULL COMMENT '开始日期',
  `END_DATE` datetime NOT NULL COMMENT '结束日期',
  `FINPROD_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '资产代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`DEL_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '个性化剔除资产' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_individ_condition
-- ----------------------------
DROP TABLE IF EXISTS `li_individ_condition`;
CREATE TABLE `li_individ_condition`  (
  `CONDITION_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '条件设置编号',
  `PRT_BAG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合(包)代码',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标编号',
  `CONDITION_ITEM` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '条件项',
  `CONTROL_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '控制类型',
  `VALUE_STR` decimal(30, 4) NOT NULL COMMENT '数值(起)',
  `VALUE_END` decimal(30, 4) NULL DEFAULT NULL COMMENT '数值(未)',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`CONDITION_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '个性化条件设置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_individ_condition_custom
-- ----------------------------
DROP TABLE IF EXISTS `li_individ_condition_custom`;
CREATE TABLE `li_individ_condition_custom`  (
  `CONDITION_ITEM` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '条件代码',
  `CONDITION_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '条件名称',
  `CONDITION_UNIT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '单位',
  `CONDITION_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '类型',
  `CONTENT` text CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '内容',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`CONDITION_ITEM`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '监督指标自定义条件' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_individ_condition_line
-- ----------------------------
DROP TABLE IF EXISTS `li_individ_condition_line`;
CREATE TABLE `li_individ_condition_line`  (
  `CONDITION_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '条件设置编号',
  `PRT_BAG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合(包)代码',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '监督指标编号',
  `CONDITION_ITEM` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '条件项',
  `CONTROL_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '控制类型',
  `VALUE_STR` decimal(30, 14) NOT NULL COMMENT '数值（起）',
  `VALUE_END` decimal(30, 14) NULL DEFAULT NULL COMMENT '数值（末）',
  `WARN_COND` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '预警线',
  `APPROVE_COND` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '审批线',
  `FOUL_COND` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '违规线',
  `IS_BAG_CALC` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '组合包是否计算',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '更新人',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '创建时间',
  PRIMARY KEY (`CONDITION_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '监督指标自定义条件阈值' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_individ_special_stage
-- ----------------------------
DROP TABLE IF EXISTS `li_individ_special_stage`;
CREATE TABLE `li_individ_special_stage`  (
  `UNITE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '特殊阶段编号',
  `PRT_BAG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合(包)代码',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标编号',
  `START_DATE` datetime NOT NULL COMMENT '开始日期',
  `END_DATE` datetime NOT NULL COMMENT '结束日期',
  `UNITE_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '阶段类型（特殊阶段，特殊资产阶段）',
  `FINPROD_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '资产代码',
  `WARN_COND` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '预警条件(浮动设置及浮动值也存在里面)',
  `APPROVE_COND` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '审批条件(浮动设置及浮动值也存在里面)',
  `FOUL_COND` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '违规条件(浮动设置及浮动值也存在里面)',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`UNITE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '个性化特殊阶段' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_individ_unite
-- ----------------------------
DROP TABLE IF EXISTS `li_individ_unite`;
CREATE TABLE `li_individ_unite`  (
  `UNITE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '联合设置编号',
  `PRT_BAG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合(包)代码',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标编号',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`UNITE_ID`, `PRT_BAG_ID`, `IND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '个性化联合设置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_isup_fix_recode
-- ----------------------------
DROP TABLE IF EXISTS `li_isup_fix_recode`;
CREATE TABLE `li_isup_fix_recode`  (
  `PARA_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数代码',
  `CONTENT` longtext CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '固定值',
  `VALID_DATE` datetime NOT NULL COMMENT '有效日期',
  `NOTIFY_DATE` datetime NULL DEFAULT NULL COMMENT '主动提醒日期',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`PARA_CODE`, `VALID_DATE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '风险指标固定值参数明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_isup_indicator
-- ----------------------------
DROP TABLE IF EXISTS `li_isup_indicator`;
CREATE TABLE `li_isup_indicator`  (
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '监督指标编号',
  `IND_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '监督指标名称',
  `IND_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标类型',
  `EXPR` text CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '表达式',
  `SUP_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '监督类型(SUPERVISION:监管,INTERNAL:内控)',
  `TIME_POINT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '监督时点(委托监控,交易监控,事后监控),多个用逗号分隔',
  `SUP_FREQUENCY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '监督频率(日间、日终)',
  `SUP_DIRECTION` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '监控方向',
  `WARN_COND` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '预警条件',
  `APPROVE_COND` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '审批条件',
  `FOUL_COND` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '违规条件',
  `IS_ADJUST` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否调整期',
  `ADJUST` int NULL DEFAULT NULL COMMENT '调整期时间(天)',
  `IS_ENABLED` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '是否启用(是，否)，默认为是',
  `MEMO` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `IS_EXCP_WHEN_DIV_ZERO` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '除0是否异常',
  `COMPARE_DAYS` int NULL DEFAULT NULL COMMENT '比较天数',
  `IS_DISPLAY_ORIGINAL` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否显示原值',
  `STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT 'E',
  `li_ind_label` varchar(256) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '限额指标标签',
  `INDEX_STYLE_CLASSIFY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ADJUSTCALENDAR` varchar(10) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '调整时间日历',
  `PENETRATION_RULE` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '穿透规则',
  `RISK_CATE` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '风险大类',
  `METRIC_PROP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '指标属性',
  `METRIC_FREQ` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '监测频率',
  `LEAD_MANAGE` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '牵头管理部门',
  `RESPONSIBLE_DEPART` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '责任部门',
  `REGULATORY_REQUIRE` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '监管要求',
  `DECIMAL_METHOD` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '小数保留方式',
  `IND_NUMBER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '指标编号',
  PRIMARY KEY (`IND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '风险监督指标' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_isup_indicator_para
-- ----------------------------
DROP TABLE IF EXISTS `li_isup_indicator_para`;
CREATE TABLE `li_isup_indicator_para`  (
  `PARA_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数代码',
  `PARA_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数名称',
  `IS_FORBID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '是否禁(可)投类',
  `FORBID_ENUM` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '禁(可)投可选项',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `MODEL_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模板代码',
  `MODEL_VALUE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '设置的模板变量',
  `IS_UP_REDIS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT 'Y' COMMENT '是否更新Redis',
  `PARAM_DATA_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数数据类型',
  PRIMARY KEY (`PARA_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '风险监督指标参数' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_isup_indicator_para_dtl
-- ----------------------------
DROP TABLE IF EXISTS `li_isup_indicator_para_dtl`;
CREATE TABLE `li_isup_indicator_para_dtl`  (
  `PARA_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数代码',
  `PARA_GRANULARITY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数粒度(预占，实占，日间，日终等)',
  `PARA_DISPLAY_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数实现类型(SQL:SQL,PLUGIN:类名,FIX:固定值)',
  `CONTENT` longtext CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数内容',
  `REDIS_FIELD` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT 'Redis存储识别域（识别风险事件）',
  `IS_FRESH_CAN_TRD` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '刷新时是否能做交易',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`PARA_CODE`, `PARA_GRANULARITY`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '监督指标参数明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_isup_log
-- ----------------------------
DROP TABLE IF EXISTS `li_isup_log`;
CREATE TABLE `li_isup_log`  (
  `LOG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '日志编号',
  `FUNCTION_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '机能代码',
  `PORTFOLIO_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '组合或组合包代码\n',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '监督指标编号',
  `LOG_LVL` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '日志级别(INFO:提示,ERROR:错误)\n',
  `MESSAGE` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '日志消息\n',
  `LOG_TIME` datetime NOT NULL COMMENT '日志时间\n',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`LOG_ID`, `FUNCTION_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '风险监督日志（监督指标值生成用）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_isup_rectify
-- ----------------------------
DROP TABLE IF EXISTS `li_isup_rectify`;
CREATE TABLE `li_isup_rectify`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `RECTIFY_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '整改ID',
  `RECTIFY_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '整改名称',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_TIME` timestamp NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` timestamp NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_isup_rectify_det
-- ----------------------------
DROP TABLE IF EXISTS `li_isup_rectify_det`;
CREATE TABLE `li_isup_rectify_det`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `SN` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '序号',
  `RECTIFY_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '整改ID',
  `issue_type` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `issue_source` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ISSUE_TEXT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '问题描述',
  `RECTIFY_PLAN` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '整改计划',
  `RECTIFY_START_DATE` date NULL DEFAULT NULL COMMENT '整改开始时间',
  `RECTIFY_END_DATE` date NULL DEFAULT NULL COMMENT '整改截止时间',
  `RECTIFY_PLAN_IMPL` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '整改计划落实情况',
  `IS_RECTIFY` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否完成整改',
  `RECTIFY_CONTACT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `PROOF_MATERIAL` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '是否完成整改',
  `evaluate_sec` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `IS_RECOGNIZED` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否认可银行整改情况',
  `SUPERVISION_OPTION` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '监管意见',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_TIME` timestamp NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` timestamp NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入方式',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_mst_bank_netvalue
-- ----------------------------
DROP TABLE IF EXISTS `li_mst_bank_netvalue`;
CREATE TABLE `li_mst_bank_netvalue`  (
  `SEQNO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主体代码，对应市场机构表customer_id',
  `CUSTOMER_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主体代码，对应市场机构表customer_id',
  `NET_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '净资产（亿元）',
  `EFF_DATE` datetime NOT NULL COMMENT '更新时间',
  `VAL_STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '状态 E:有效 D:失效',
  `REMARK` varchar(1000) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQNO`) USING BTREE,
  INDEX `idx_li_mst_bank_netvalue`(`CUSTOMER_ID` ASC, `EFF_DATE` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '商业银行净资产信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_portfolio_indicator
-- ----------------------------
DROP TABLE IF EXISTS `li_portfolio_indicator`;
CREATE TABLE `li_portfolio_indicator`  (
  `PORTFOLIO_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合代码，包括组合包代码',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '监督指标编号',
  `PORTFOLIO_LEVEL` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合层次(单组合,组合包)',
  `START_DATE` datetime NULL DEFAULT NULL COMMENT '有效区间开始',
  `END_DATE` datetime NULL DEFAULT NULL COMMENT '有效区间结束',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `CAPITAL_SOURCE` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '资金来源',
  `INPUT_TYPE` varchar(10) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`PORTFOLIO_ID`, `IND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '风险组合监督指标' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_portfolio_package
-- ----------------------------
DROP TABLE IF EXISTS `li_portfolio_package`;
CREATE TABLE `li_portfolio_package`  (
  `PTL_BAG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合包代码',
  `PTL_BAG_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合包名称',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`PTL_BAG_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '风险组合包' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_portfolio_package_dtl
-- ----------------------------
DROP TABLE IF EXISTS `li_portfolio_package_dtl`;
CREATE TABLE `li_portfolio_package_dtl`  (
  `PTL_BAG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合包代码',
  `PORTFOLIO_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(10) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`PTL_BAG_ID`, `PORTFOLIO_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '风险组合包明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_ptl_param_pool_config
-- ----------------------------
DROP TABLE IF EXISTS `li_ptl_param_pool_config`;
CREATE TABLE `li_ptl_param_pool_config`  (
  `PTL_BAG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合包代码',
  `LINK_SIGN` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '连接符',
  `CLASSIFY_DIMENSION` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '分类维度',
  `CLASSIFY_DIMENSION_VAL` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '分类维度值,多个用逗号分隔',
  `PARAM_NUM` int NULL DEFAULT NULL COMMENT '参数序号',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`PTL_BAG_ID`, `CLASSIFY_DIMENSION`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '组合参数入池配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_rule_indicator
-- ----------------------------
DROP TABLE IF EXISTS `li_rule_indicator`;
CREATE TABLE `li_rule_indicator`  (
  `RULE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合代码，包括组合包代码',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '监督指标编号',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`RULE_ID`, `IND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '规则指标关联' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_rule_info
-- ----------------------------
DROP TABLE IF EXISTS `li_rule_info`;
CREATE TABLE `li_rule_info`  (
  `RULE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合包代码',
  `RULE_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '规则名称',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`RULE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '规则信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_rule_pool_config
-- ----------------------------
DROP TABLE IF EXISTS `li_rule_pool_config`;
CREATE TABLE `li_rule_pool_config`  (
  `RULE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合包代码',
  `CLASSIFY_DIMENSION` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '分类维度',
  `CLASSIFY_DIMENSION_VAL` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '分类维度值,多个用逗号分隔',
  `LINK_SIGN` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '连接符',
  `PARAM_NUM` int NULL DEFAULT NULL COMMENT '参数序号',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`RULE_ID`, `CLASSIFY_DIMENSION`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '规则入池配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_specific_asset_type
-- ----------------------------
DROP TABLE IF EXISTS `li_specific_asset_type`;
CREATE TABLE `li_specific_asset_type`  (
  `SPECIFIC_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '特殊资产类型ID',
  `BRANCH` int NOT NULL COMMENT '分支序号',
  `TYPE_1` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '一级分类',
  `TYPE_2` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '二级分类',
  `TYPE_3` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '三级分类',
  `TYPE_4` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '业务类型',
  `FINPROD_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '资产代码',
  `IS_BADASSET` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否不良资产/收受益权',
  `IS_UNLISTEDEQUITY` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否未上市股权/收受益权',
  `IS_REGULATION` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否国务院银行业监督管理机构另有规定',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `IS_CREDIT_ASSET` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否信贷资产及其收受益权',
  `IS_FLOW_LIMITED` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否流动性受限',
  `IS_EARLY_WITHDRAWALS` varchar(1) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`SPECIFIC_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '特定资产类型设置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_user_search_condition
-- ----------------------------
DROP TABLE IF EXISTS `li_user_search_condition`;
CREATE TABLE `li_user_search_condition`  (
  `ID` bigint NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `FORM_ID` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '表单唯一ID',
  `USER_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户ID，关联用户表',
  `JSON` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '表单JSON字串',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE,
  UNIQUE INDEX `uk_form_id`(`FORM_ID` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 14 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户搜索条件记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for msg_ind_threshold_set
-- ----------------------------
DROP TABLE IF EXISTS `msg_ind_threshold_set`;
CREATE TABLE `msg_ind_threshold_set`  (
  `SEQ_NO` varchar(50) CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL COMMENT '流水号',
  `PORT_KIND_ID` varchar(50) CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL COMMENT '组合分类编号',
  `IND_CODE` varchar(50) CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL COMMENT '指标代码 字典值',
  `OPERATOR` varchar(32) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '比较符 字典值',
  `THRESHOLD_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '阈值',
  `UNIT` varchar(32) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '单位 字典值',
  `LABEL_DECIMAL` varchar(32) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '小数位',
  `IS_MSG_SEND` varchar(20) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '是否短信通知发送, Y 或 N',
  `MSG_SEND_ROLE` text CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL COMMENT '短信通知角色列表',
  `IS_SYS_SEND` varchar(20) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '是否系统通知发送 Y 或 N',
  `SYS_SEND_ROLE` text CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL COMMENT '系统通知角色列表',
  `IS_OTHER_SEND` varchar(20) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '是否其他通知发送 Y 或 N 冗余字段，暂时不用',
  `OTHER_SEND_ROLE` text CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL COMMENT '其他通知角色列表 冗余字段，暂时不用',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = latin1 COLLATE = latin1_swedish_ci COMMENT = '指标阈值配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for msg_send_situation
-- ----------------------------
DROP TABLE IF EXISTS `msg_send_situation`;
CREATE TABLE `msg_send_situation`  (
  `USER_ID` varchar(50) CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL COMMENT '用户ID',
  `MSG_TYPE` varchar(2) CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL COMMENT '消息类型',
  `PHONE` varchar(32) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '手机号',
  `SEND_DATE` date NOT NULL COMMENT '发送日期',
  `SEND_CONTENT` text CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL COMMENT '发送内容',
  `SEND_STATUS` varchar(128) CHARACTER SET latin1 COLLATE latin1_swedish_ci NULL DEFAULT NULL COMMENT '发送状态',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  PRIMARY KEY (`USER_ID`, `MSG_TYPE`, `SEND_DATE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = latin1 COLLATE = latin1_swedish_ci COMMENT = '通知消息发送情况表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for mst_business_id_rule
-- ----------------------------
DROP TABLE IF EXISTS `mst_business_id_rule`;
CREATE TABLE `mst_business_id_rule`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '业务编号规则序号',
  `COMMON_BUSINESS_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '共通业务类型',
  `TYPE_1` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '一级分类',
  `TYPE_2` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '二级分类',
  `TYPE_3` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '三级分类',
  `TYPE_4` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '四级分类',
  `TYPE_5` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '五级分类',
  `TYPE_6` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '六级分类',
  `BUSINESS_ID_RULE_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '业务编号生成规则',
  `PREFIX_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '前缀名',
  `PREFIX_SEQUENCE_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '前缀生成用序列名称',
  `PREFIX_SEQUENCE_LEN` int NULL DEFAULT NULL COMMENT '前缀生成用序列长度',
  `POSTFIX_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '后缀名',
  `POSTFIX_SEQUENCE_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '后缀生成用序列名称',
  `POSTFIX_SEQUENCE_LEN` int NULL DEFAULT NULL COMMENT '后缀生成用序列长度',
  `DATE_RULE_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '日期规则',
  `BUSINESS_ID_SERVICE_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '业务编号生成类名（业务编号生成规则为05:独特规则时必输）',
  `BUSINESS_ID_METHOD_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '业务编号生成方法',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '业务编号规则表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for mx_level
-- ----------------------------
DROP TABLE IF EXISTS `mx_level`;
CREATE TABLE `mx_level`  (
  `code` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '主层级代码',
  `LV1` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '一级分类',
  `LV2` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '二级分类',
  `LV3` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '三级分类',
  `modelcode` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模型编码',
  `modelname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模型名称',
  `SOURCE_TABLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '来源表',
  `class` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类',
  `apicode` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'api编码',
  `apiname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'api名称'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ptl_card_comment_info
-- ----------------------------
DROP TABLE IF EXISTS `ptl_card_comment_info`;
CREATE TABLE `ptl_card_comment_info`  (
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

-- ----------------------------
-- Table structure for ptl_card_info
-- ----------------------------
DROP TABLE IF EXISTS `ptl_card_info`;
CREATE TABLE `ptl_card_info`  (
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

-- ----------------------------
-- Table structure for ptl_current_card_form_cols
-- ----------------------------
DROP TABLE IF EXISTS `ptl_current_card_form_cols`;
CREATE TABLE `ptl_current_card_form_cols`  (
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

-- ----------------------------
-- Table structure for ptl_kind_conf_info
-- ----------------------------
DROP TABLE IF EXISTS `ptl_kind_conf_info`;
CREATE TABLE `ptl_kind_conf_info`  (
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

-- ----------------------------
-- Table structure for ptl_panel_info
-- ----------------------------
DROP TABLE IF EXISTS `ptl_panel_info`;
CREATE TABLE `ptl_panel_info`  (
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

-- ----------------------------
-- Table structure for ptl_portfolio
-- ----------------------------
DROP TABLE IF EXISTS `ptl_portfolio`;
CREATE TABLE `ptl_portfolio`  (
  `PORTFOLIO_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合代码',
  `PORTFOLIO_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '组合类型，管理组合、投资组合、资金单元、过渡组合',
  `PORTFOLIO_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '组合名称',
  `VDATE` datetime NULL DEFAULT NULL COMMENT '组合开始日',
  `MDATE` datetime NULL DEFAULT NULL COMMENT '组合结束日',
  `PROFIT_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '收益类型，预期收益型/净值型/货币型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INCOME_FLAG` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否保本',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `PARENT_PORTFOLIO_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '母组合代码',
  `INVEST_YESORNO` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否能投资',
  `RISK_ENABLED` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT 'Y' COMMENT '是否启用风险',
  `INV_MANAGER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '投资经理',
  `STRATEGY_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '策略类型',
  `BENCHMARK` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '业绩基准',
  PRIMARY KEY (`PORTFOLIO_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '组合' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ptl_report_his_info
-- ----------------------------
DROP TABLE IF EXISTS `ptl_report_his_info`;
CREATE TABLE `ptl_report_his_info`  (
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

-- ----------------------------
-- Table structure for ptl_sec_valution
-- ----------------------------
DROP TABLE IF EXISTS `ptl_sec_valution`;
CREATE TABLE `ptl_sec_valution`  (
  `CDATE` datetime NOT NULL COMMENT '日期',
  `PORTFOLIO_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '组合代码',
  `FINPROD_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '金融产品代码',
  `INV_AIM` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '投资目的',
  `CCY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '币种',
  `SHARE_AMT` decimal(30, 4) NULL DEFAULT NULL COMMENT '数量',
  `TDY_FLOAT_INGPL` decimal(30, 2) NULL DEFAULT NULL COMMENT '公允价值变动',
  `DSC_COST_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '摊销总成本，券面+利息调整',
  `DSC_CLEAN_PRICE` decimal(30, 14) NULL DEFAULT NULL COMMENT '摊销成本净价',
  `TDY_INTINCEXP` decimal(30, 2) NULL DEFAULT NULL COMMENT '当日应计利息',
  `BUY_COST_AMT` decimal(30, 14) NULL DEFAULT NULL COMMENT '买入总成本，暂时不用',
  `BUY_CLEAN_PRICE` decimal(30, 14) NULL DEFAULT NULL COMMENT '买入成本净价，暂时不用',
  `MARKET_VALUE` decimal(30, 2) NULL DEFAULT NULL COMMENT '市值，暂时不用',
  `MARKET_CLEAN_PRICE` decimal(30, 14) NULL DEFAULT NULL COMMENT '市价净价，暂时不用',
  `TDY_DSCINCEXP_ADD` decimal(30, 2) NULL DEFAULT NULL COMMENT '当日发生摊销收入，暂时不用',
  `TDY_INTINCEXP_ADD` decimal(30, 2) NULL DEFAULT NULL COMMENT '当日发生利息收入，暂时不用',
  `TDY_DSCLOSS_ADD` decimal(30, 2) NULL DEFAULT NULL COMMENT '当日发生价差收入，暂时不用',
  `TDY_FLOAT_INGPL_ADD` decimal(30, 2) NULL DEFAULT NULL COMMENT '当日发生浮动盈亏，暂时不用',
  `TDY_FEE_ADD` decimal(30, 2) NULL DEFAULT NULL COMMENT '当日发生费用支出，暂时不用',
  `ACCU_NET_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '累计单位净值，暂时不用',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `ACT_D_YIELD` decimal(30, 14) NULL DEFAULT NULL COMMENT '实际日利率',
  `SEC_ACCT_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT '999999' COMMENT '证券管理账户/通道代码，无通道无证券管理账户的存999999，目前不管证券管理户维度',
  `DELAY_PAY_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '待清算资金',
  `B_CCY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '本位币',
  `TDY_FLOAT_INGPL_B` decimal(30, 2) NULL DEFAULT NULL COMMENT '公允价值变动_本位币',
  `DSC_COST_AMT_B` decimal(30, 14) NULL DEFAULT NULL COMMENT '摊销总成本_本位币',
  `DSC_CLEAN_PRICE_B` decimal(30, 14) NULL DEFAULT NULL COMMENT '摊销成本净价_本位币，摊销总成本/数量',
  `DELAY_PAY_AMT_B` decimal(30, 2) NULL DEFAULT NULL COMMENT '待清算资金_本位币， 还本/付息区间后未支付的本金/利息，T+1交易，资金清算金额',
  `TDY_INTINCEXP_B` decimal(30, 2) NULL DEFAULT NULL COMMENT '当日应计利息_本位币',
  `IN_TDY_INTINCEXP` decimal(30, 2) NULL DEFAULT NULL COMMENT '收入端应计利息_原币',
  `OUT_TDY_INTINCEXP` decimal(30, 2) NULL DEFAULT NULL COMMENT '支出端应计利息_原币',
  `END_DAYS_1` bigint NULL DEFAULT NULL COMMENT '剩余期限，下一个付息日行权日-计算日',
  `END_DAYS_2` bigint NULL DEFAULT NULL COMMENT '剩余存续期限,到期日-计算日',
  `INT_RATE` decimal(30, 14) NULL DEFAULT NULL COMMENT '计提利率',
  `TDY_DSCLOSS_ADD_B` decimal(30, 2) NULL DEFAULT NULL COMMENT '当日价差收入_本币',
  `GEN_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '生成方式',
  PRIMARY KEY (`CDATE`, `PORTFOLIO_ID`, `FINPROD_ID`, `INV_AIM`, `SEC_ACCT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '组合资产估值' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ptl_user_port
-- ----------------------------
DROP TABLE IF EXISTS `ptl_user_port`;
CREATE TABLE `ptl_user_port`  (
  `USER_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户名',
  `PORTFOLIO_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '组合代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`USER_ID`, `PORTFOLIO_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户默认组合' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_blob_triggers
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_blob_triggers`;
CREATE TABLE `qrtz_blob_triggers`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `BLOB_DATA` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL,
  PRIMARY KEY (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) USING BTREE,
  CONSTRAINT `qrtz_blob_triggers_ibfk_1` FOREIGN KEY (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) REFERENCES `qrtz_triggers` (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_calendars
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_calendars`;
CREATE TABLE `qrtz_calendars`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `CALENDAR_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `CALENDAR` longblob NOT NULL,
  PRIMARY KEY (`SCHED_NAME`, `CALENDAR_NAME`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_cron_triggers
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_cron_triggers`;
CREATE TABLE `qrtz_cron_triggers`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `CRON_EXPRESSION` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TIME_ZONE_ID` varchar(80) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) USING BTREE,
  CONSTRAINT `qrtz_cron_triggers_ibfk_1` FOREIGN KEY (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) REFERENCES `qrtz_triggers` (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_fired_triggers
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_fired_triggers`;
CREATE TABLE `qrtz_fired_triggers`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `ENTRY_ID` varchar(95) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `INSTANCE_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `FIRED_TIME` decimal(13, 0) NOT NULL,
  `SCHED_TIME` decimal(13, 0) NOT NULL,
  `PRIORITY` decimal(13, 0) NOT NULL,
  `STATE` varchar(16) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `JOB_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `JOB_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `IS_NONCONCURRENT` varchar(1) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `REQUESTS_RECOVERY` varchar(1) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`SCHED_NAME`, `ENTRY_ID`) USING BTREE,
  INDEX `IDX_QRTZ_FT_INST_JOB_REQ_RCVRY`(`REQUESTS_RECOVERY` ASC, `SCHED_NAME` ASC, `INSTANCE_NAME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_FT_JG`(`JOB_GROUP` ASC, `SCHED_NAME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_FT_J_G`(`JOB_NAME` ASC, `JOB_GROUP` ASC, `SCHED_NAME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_FT_TG`(`SCHED_NAME` ASC, `TRIGGER_GROUP` ASC) USING BTREE,
  INDEX `IDX_QRTZ_FT_TRIG_INST_NAME`(`SCHED_NAME` ASC, `INSTANCE_NAME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_FT_T_G`(`TRIGGER_NAME` ASC, `TRIGGER_GROUP` ASC, `SCHED_NAME` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_job_details
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_job_details`;
CREATE TABLE `qrtz_job_details`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `JOB_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `JOB_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `DESCRIPTION` varchar(250) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `JOB_CLASS_NAME` varchar(250) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `IS_DURABLE` varchar(1) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `IS_NONCONCURRENT` varchar(1) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `IS_UPDATE_DATA` varchar(1) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REQUESTS_RECOVERY` varchar(1) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `JOB_DATA` longblob NULL,
  PRIMARY KEY (`SCHED_NAME`, `JOB_NAME`, `JOB_GROUP`) USING BTREE,
  INDEX `IDX_QRTZ_J_GRP`(`SCHED_NAME` ASC, `JOB_GROUP` ASC) USING BTREE,
  INDEX `IDX_QRTZ_J_REQ_RECOVERY`(`SCHED_NAME` ASC, `REQUESTS_RECOVERY` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_locks
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_locks`;
CREATE TABLE `qrtz_locks`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `LOCK_NAME` varchar(40) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  PRIMARY KEY (`SCHED_NAME`, `LOCK_NAME`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_paused_trigger_grps
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_paused_trigger_grps`;
CREATE TABLE `qrtz_paused_trigger_grps`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  PRIMARY KEY (`SCHED_NAME`, `TRIGGER_GROUP`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_scheduler_state
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_scheduler_state`;
CREATE TABLE `qrtz_scheduler_state`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `INSTANCE_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `LAST_CHECKIN_TIME` decimal(13, 0) NOT NULL,
  `CHECKIN_INTERVAL` decimal(13, 0) NOT NULL,
  PRIMARY KEY (`SCHED_NAME`, `INSTANCE_NAME`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_simple_triggers
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_simple_triggers`;
CREATE TABLE `qrtz_simple_triggers`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `REPEAT_COUNT` decimal(7, 0) NOT NULL,
  `REPEAT_INTERVAL` decimal(12, 0) NOT NULL,
  `TIMES_TRIGGERED` decimal(10, 0) NOT NULL,
  PRIMARY KEY (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) USING BTREE,
  CONSTRAINT `QRTZ_SIMPLE_TRIG_TO_TRIG_FK` FOREIGN KEY (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) REFERENCES `qrtz_triggers` (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_simprop_triggers
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_simprop_triggers`;
CREATE TABLE `qrtz_simprop_triggers`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `STR_PROP_1` text CHARACTER SET utf8 COLLATE utf8_bin NULL,
  `STR_PROP_2` text CHARACTER SET utf8 COLLATE utf8_bin NULL,
  `STR_PROP_3` text CHARACTER SET utf8 COLLATE utf8_bin NULL,
  `INT_PROP_1` decimal(10, 0) NULL DEFAULT NULL,
  `INT_PROP_2` decimal(10, 0) NULL DEFAULT NULL,
  `LONG_PROP_1` decimal(13, 0) NULL DEFAULT NULL,
  `LONG_PROP_2` decimal(13, 0) NULL DEFAULT NULL,
  `DEC_PROP_1` decimal(13, 4) NULL DEFAULT NULL,
  `DEC_PROP_2` decimal(13, 4) NULL DEFAULT NULL,
  `BOOL_PROP_1` varchar(1) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `BOOL_PROP_2` varchar(1) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) USING BTREE,
  CONSTRAINT `QRTZ_SIMPROP_TRIG_TO_TRIG_FK` FOREIGN KEY (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) REFERENCES `qrtz_triggers` (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for qrtz_triggers
-- ----------------------------
DROP TABLE IF EXISTS `qrtz_triggers`;
CREATE TABLE `qrtz_triggers`  (
  `SCHED_NAME` varchar(120) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `JOB_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `JOB_GROUP` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `DESCRIPTION` varchar(250) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `NEXT_FIRE_TIME` decimal(13, 0) NULL DEFAULT NULL,
  `PREV_FIRE_TIME` decimal(13, 0) NULL DEFAULT NULL,
  `PRIORITY` decimal(13, 0) NULL DEFAULT NULL,
  `TRIGGER_STATE` varchar(16) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TRIGGER_TYPE` varchar(8) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `START_TIME` decimal(13, 0) NOT NULL,
  `END_TIME` decimal(13, 0) NULL DEFAULT NULL,
  `CALENDAR_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `MISFIRE_INSTR` decimal(2, 0) NULL DEFAULT NULL,
  `JOB_DATA` longblob NULL,
  PRIMARY KEY (`SCHED_NAME`, `TRIGGER_NAME`, `TRIGGER_GROUP`) USING BTREE,
  INDEX `IDX_QRTZ_T_C`(`CALENDAR_NAME` ASC, `SCHED_NAME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_G`(`SCHED_NAME` ASC, `TRIGGER_GROUP` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_J`(`JOB_GROUP` ASC, `SCHED_NAME` ASC, `JOB_NAME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_JG`(`SCHED_NAME` ASC, `JOB_GROUP` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_NEXT_FIRE_TIME`(`NEXT_FIRE_TIME` ASC, `SCHED_NAME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_NFT_MISFIRE`(`SCHED_NAME` ASC, `MISFIRE_INSTR` ASC, `NEXT_FIRE_TIME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_NFT_ST`(`NEXT_FIRE_TIME` ASC, `TRIGGER_STATE` ASC, `SCHED_NAME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_NFT_ST_MISFIRE`(`MISFIRE_INSTR` ASC, `SCHED_NAME` ASC, `TRIGGER_STATE` ASC, `NEXT_FIRE_TIME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_NFT_ST_MISFIRE_GRP`(`TRIGGER_STATE` ASC, `TRIGGER_GROUP` ASC, `NEXT_FIRE_TIME` ASC, `SCHED_NAME` ASC, `MISFIRE_INSTR` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_N_G_STATE`(`SCHED_NAME` ASC, `TRIGGER_STATE` ASC, `TRIGGER_GROUP` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_N_STATE`(`TRIGGER_STATE` ASC, `SCHED_NAME` ASC, `TRIGGER_GROUP` ASC, `TRIGGER_NAME` ASC) USING BTREE,
  INDEX `IDX_QRTZ_T_STATE`(`TRIGGER_STATE` ASC, `SCHED_NAME` ASC) USING BTREE,
  INDEX `QRTZ_TRIGGER_TO_JOBS_FK`(`SCHED_NAME` ASC, `JOB_NAME` ASC, `JOB_GROUP` ASC) USING BTREE,
  CONSTRAINT `QRTZ_TRIGGER_TO_JOBS_FK` FOREIGN KEY (`SCHED_NAME`, `JOB_NAME`, `JOB_GROUP`) REFERENCES `qrtz_job_details` (`SCHED_NAME`, `JOB_NAME`, `JOB_GROUP`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for remind_event_list
-- ----------------------------
DROP TABLE IF EXISTS `remind_event_list`;
CREATE TABLE `remind_event_list`  (
  `PRIMARY_KEY_ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '唯一编码',
  `REMIND_EVENT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '待办事项',
  `REMIND_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '待办人员',
  `REMIND_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '待办部门',
  `EVENT_STATUS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事项状态',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  PRIMARY KEY (`PRIMARY_KEY_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '待办事项提醒' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_artifact
-- ----------------------------
DROP TABLE IF EXISTS `res_artifact`;
CREATE TABLE `res_artifact`  (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `artifact_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '制品 ID，唯一',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务名',
  `artifact_name` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '文件名',
  `sha256` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '内容哈希',
  `size` bigint NULL DEFAULT NULL COMMENT '大小（字节）',
  `version` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '语义版本，可选',
  `status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'UPLOADED / DISPATCHING / DISPATCHED / PARTIAL_FAILED / DEPLOYED / DELETED',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  `create_user` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '上传人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `remark` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '说明',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_artifact_id`(`artifact_id` ASC) USING BTREE,
  INDEX `idx_artifact_service`(`service_name` ASC, `create_time` ASC) USING BTREE,
  INDEX `idx_artifact_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-制品表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_artifact_dispatch
-- ----------------------------
DROP TABLE IF EXISTS `res_artifact_dispatch`;
CREATE TABLE `res_artifact_dispatch`  (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `artifact_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '制品 ID',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务名',
  `node_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点 ID',
  `endpoint` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点 endpoint',
  `status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'PENDING / RECEIVED / FAILED / DELETED',
  `stage_path` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'client 暂存路径',
  `sha256` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '内容哈希（client 回报）',
  `size` bigint NULL DEFAULT NULL COMMENT '大小（client 回报）',
  `error` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '失败原因',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '分发时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` datetime NULL DEFAULT NULL COMMENT '清理时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_dispatch`(`artifact_id` ASC, `node_id` ASC) USING BTREE,
  INDEX `idx_dispatch_node`(`node_id` ASC) USING BTREE,
  INDEX `idx_dispatch_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-制品分发表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_audit_deploy
-- ----------------------------
DROP TABLE IF EXISTS `res_audit_deploy`;
CREATE TABLE `res_audit_deploy`  (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `log_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'agent 日志 id（operationId，END 时回填）',
  `deploy_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '部署流水号，DEP-... / RBL-...',
  `type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'DEPLOY / ROLLBACK',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务名',
  `version` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '版本号',
  `operator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人',
  `target_path` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '部署目标路径',
  `backup_path` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备份路径（回滚用）',
  `artifact_name` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '制品名',
  `artifact_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '制品 ID',
  `runtime_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '运行类型 DOCKER / SYSTEMD / DASK',
  `runtime_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '容器名/单元名',
  `success` tinyint NULL DEFAULT NULL COMMENT '最终结果 1=成功 0=失败',
  `rolled_back` tinyint NULL DEFAULT NULL COMMENT '是否已自动回滚 1/0',
  `started_at` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `ended_at` datetime NULL DEFAULT NULL COMMENT '结束时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_audit_deploy_id`(`deploy_id` ASC) USING BTREE,
  INDEX `idx_audit_service`(`service_name` ASC, `started_at` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-部署审计主表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_audit_step
-- ----------------------------
DROP TABLE IF EXISTS `res_audit_step`;
CREATE TABLE `res_audit_step`  (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `deploy_log_id` bigint NOT NULL COMMENT '关联 res_audit_deploy.id',
  `step_order` int NULL DEFAULT 0 COMMENT '步骤执行顺序，用于排序',
  `step` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '步骤名 BEGIN / STOP / BACKUP / REPLACE_ARTIFACT / START / HEALTH_CHECK / RESTORE / END',
  `success` tinyint NULL DEFAULT NULL COMMENT '步骤结果 1/0',
  `message` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '人类可读描述',
  `error` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '失败原因',
  `elapsed_ms` bigint NULL DEFAULT NULL COMMENT '耗时毫秒',
  `extra_json` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '该步骤特有字段 JSON（sha256/size/backupFile 等）',
  `ts` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_audit_step_log`(`deploy_log_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-部署审计步骤表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_audit_step_detail
-- ----------------------------
DROP TABLE IF EXISTS `res_audit_step_detail`;
CREATE TABLE `res_audit_step_detail`  (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `step_id` bigint NOT NULL COMMENT '关联 res_audit_step.id',
  `seq` int NULL DEFAULT 0 COMMENT '第几个 check',
  `success` tinyint NULL DEFAULT NULL COMMENT '本次 check 结果 1/0',
  `error` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '失败原因',
  `extra_json` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'logWarnings 等详情 JSON',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_audit_detail_step`(`step_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-部署审计明细表（HEALTH_CHECK 的 checks）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_decision_candidate
-- ----------------------------
DROP TABLE IF EXISTS `res_decision_candidate`;
CREATE TABLE `res_decision_candidate`  (
  `id` bigint NOT NULL COMMENT '主键',
  `decision_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '决策号',
  `node_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '候选节点',
  `target_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '候选目标',
  `endpoint` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '候选endpoint，命中行用于重建决策结果',
  `role` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '角色',
  `eligible` tinyint NOT NULL DEFAULT 0 COMMENT '是否进入可行集',
  `reject_reason` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '过滤原因枚举',
  `remaining_cpu_cores` decimal(10, 2) NULL DEFAULT NULL COMMENT '派发后剩余CPU',
  `remaining_memory_mb` bigint NULL DEFAULT NULL COMMENT '派发后剩余内存',
  `active_reservations` int NULL DEFAULT NULL COMMENT '当前有效预留数',
  `selected` tinyint NOT NULL DEFAULT 0 COMMENT '是否被选中',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_decision`(`decision_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-决策候选明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_deployment
-- ----------------------------
DROP TABLE IF EXISTS `res_deployment`;
CREATE TABLE `res_deployment`  (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `deploy_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '部署流水号，DEP-... / RBL-...',
  `relation_deploy_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关联的之前部署流水号（回滚时指向被回滚部署，自动回滚时指向上一次部署）',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务名',
  `artifact_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '制品ID，关联 res_artifact.artifact_id',
  `version` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '目标版本号',
  `op_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'DEPLOY / ROLLBACK',
  `status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'RUNNING / SUCCEEDED / PARTIAL_FAILED / FAILED',
  `auto_rollback` tinyint NULL DEFAULT 0 COMMENT '是否自动回滚',
  `artifact_name` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '部署包文件名',
  `artifact_hash` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '部署包 SHA-256',
  `total_nodes` int NULL DEFAULT 0 COMMENT '目标节点总数',
  `success_nodes` int NULL DEFAULT 0 COMMENT '成功节点数',
  `failed_nodes` int NULL DEFAULT 0 COMMENT '失败节点数',
  `description` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '说明',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时间',
  `create_user` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '发起人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '完成时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_deploy_id`(`deploy_id` ASC) USING BTREE,
  INDEX `idx_deploy_service`(`service_name` ASC, `create_time` ASC) USING BTREE,
  INDEX `idx_deploy_artifact`(`artifact_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-部署编排主表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_deployment_node
-- ----------------------------
DROP TABLE IF EXISTS `res_deployment_node`;
CREATE TABLE `res_deployment_node`  (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `deploy_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '部署流水号，关联 res_deployment.deploy_id',
  `node_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点稳定标识',
  `runtime_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '容器名/单元名',
  `endpoint` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点 endpoint',
  `status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'RUNNING / SUCCEEDED / FAILED / ROLLED_BACK',
  `backup_file` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '该节点本次备份文件路径，回滚用',
  `error` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '失败原因',
  `detail` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'agent 返回的完整步骤结果 JSON（审计）',
  `start_time` datetime NULL DEFAULT NULL COMMENT '节点开始时间',
  `end_time` datetime NULL DEFAULT NULL COMMENT '节点结束时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_depnode_deploy`(`deploy_id` ASC) USING BTREE,
  INDEX `idx_depnode_node`(`node_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-部署编排节点执行记录' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_execution_profile_sample
-- ----------------------------
DROP TABLE IF EXISTS `res_execution_profile_sample`;
CREATE TABLE `res_execution_profile_sample`  (
  `id` bigint NOT NULL COMMENT '主键',
  `interface_seq_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '接口标识',
  `job_api` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '具体API',
  `algorithm_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '算法编码',
  `algorithm_version` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '算法版本',
  `execution_mode` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行模式',
  `size_bucket` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '输入规模区间，如 0-1w/1w-10w/10w+',
  `task_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关联任务号',
  `node_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '实际执行节点',
  `actual_cpu_cores` decimal(10, 2) NULL DEFAULT NULL COMMENT '实际CPU峰值(核)',
  `actual_memory_mb` bigint NULL DEFAULT NULL COMMENT '实际内存峰值(MB)',
  `duration_seconds` bigint NULL DEFAULT NULL COMMENT '实际耗时(秒)',
  `input_size` bigint NULL DEFAULT NULL COMMENT '输入规模',
  `success` tinyint NOT NULL DEFAULT 1 COMMENT '是否成功样本',
  `excluded` tinyint NOT NULL DEFAULT 0 COMMENT '是否因异常被排除出统计',
  `recorded_at` datetime NOT NULL COMMENT '采集时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_profile_key`(`interface_seq_no` ASC, `job_api` ASC, `algorithm_code` ASC, `algorithm_version` ASC, `execution_mode` ASC, `size_bucket` ASC) USING BTREE,
  INDEX `idx_recorded`(`recorded_at` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-执行画像样本' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_execution_target
-- ----------------------------
DROP TABLE IF EXISTS `res_execution_target`;
CREATE TABLE `res_execution_target`  (
  `id` bigint NOT NULL COMMENT '主键',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '所属资源服务',
  `node_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点稳定标识，非IP',
  `target_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目标稳定标识，全局唯一',
  `runtime_name` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '容器名/容器ID/systemd单元名',
  `endpoint` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '实际调用地址，可变',
  `deploy_path` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '该节点部署路径，前端修改后回填，覆盖服务级 targetPath',
  `protocol` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'endpoint 协议，如 http/https',
  `port` int NULL DEFAULT NULL COMMENT 'endpoint 端口',
  `role` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'SINGLE' COMMENT 'SINGLE/DRIVER/SCHEDULER/WORKER',
  `cluster_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'Dask集群标识',
  `max_concurrency` int NULL DEFAULT NULL COMMENT '覆盖资源服务的并发上限',
  `cpu_limit_cores` decimal(10, 2) NULL DEFAULT NULL COMMENT '容器级CPU上限(核)',
  `memory_limit_mb` bigint NULL DEFAULT NULL COMMENT '容器级内存上限(MB)',
  `dispatch_state` varchar(24) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DRAINING/MAINTAINING/QUARANTINED',
  `health_state` varchar(24) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'UNKNOWN' COMMENT 'HEALTHY/SUB_HEALTHY/UNHEALTHY/UNKNOWN',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_target_id`(`target_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_service_node_role`(`service_name` ASC, `node_id` ASC, `role` ASC, `runtime_name` ASC) USING BTREE,
  INDEX `idx_service_enabled`(`service_name` ASC, `enabled` ASC, `dispatch_state` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-受管执行目标' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_node_snapshot
-- ----------------------------
DROP TABLE IF EXISTS `res_node_snapshot`;
CREATE TABLE `res_node_snapshot`  (
  `node_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点稳定标识',
  `instance_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT 'Agent实例ID，客户端每次启动生成，与seq联合判断防乱序',
  `seq` bigint NOT NULL DEFAULT 0 COMMENT 'Agent上报序号，防乱序覆盖',
  `logical_processors` int NULL DEFAULT NULL COMMENT '逻辑CPU核数',
  `cpu_usage_percent` decimal(8, 2) NULL DEFAULT NULL COMMENT 'CPU使用率',
  `memory_total_bytes` bigint NULL DEFAULT NULL COMMENT '内存总量(字节)',
  `memory_available_bytes` bigint NULL DEFAULT NULL COMMENT '可用内存(字节)',
  `disk_total_bytes` bigint NULL DEFAULT NULL COMMENT '磁盘总量(字节)',
  `disk_available_bytes` bigint NULL DEFAULT NULL COMMENT '可用磁盘(字节)',
  `docker_available` tinyint NULL DEFAULT NULL COMMENT 'Docker是否可用',
  `payload` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '完整快照原文（容器/worker明细），选机时解析',
  `received_at` datetime NOT NULL COMMENT '中台接收时间，用于过期判定',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`node_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-节点最新资源快照' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_placement_decision
-- ----------------------------
DROP TABLE IF EXISTS `res_placement_decision`;
CREATE TABLE `res_placement_decision`  (
  `id` bigint NOT NULL COMMENT '主键',
  `decision_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '决策号',
  `task_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务号',
  `interface_seq_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'task interface id',
  `job_api` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'job api',
  `status` varchar(24) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'LEGACY_ROUTE/SELECTED/QUEUED/REJECTED/RELEASED',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '命中的资源服务',
  `execution_mode` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行模式',
  `budget_cpu_cores` decimal(10, 2) NULL DEFAULT NULL COMMENT '预算CPU(核)',
  `budget_memory_mb` bigint NULL DEFAULT NULL COMMENT '预算内存(MB)',
  `budget_disk_mb` bigint NULL DEFAULT NULL COMMENT '预算磁盘(MB)',
  `budget_duration_sec` bigint NULL DEFAULT NULL COMMENT '预计时长(秒)',
  `budget_source` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'DEFAULT_PROFILE/REQUEST_HINT/HISTORICAL_PROFILE/FORCED_PROFILE',
  `candidate_count` int NOT NULL DEFAULT 0 COMMENT '候选目标数量',
  `selected_node_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最终选中节点',
  `selected_target_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最终选中目标',
  `selected_endpoint` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最终选中endpoint，内部字段不向前端暴露',
  `reason` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '选择理由或排队/拒绝原因',
  `epoch` bigint NOT NULL DEFAULT 0 COMMENT '调度纪元，集群期启用',
  `expires_at` datetime NULL DEFAULT NULL COMMENT '决策/预留有效期',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_decision_id`(`decision_id` ASC) USING BTREE,
  INDEX `idx_task_id`(`task_id` ASC) USING BTREE,
  INDEX `idx_service_time`(`service_name` ASC, `create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-调度决策' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_release_record
-- ----------------------------
DROP TABLE IF EXISTS `res_release_record`;
CREATE TABLE `res_release_record`  (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `release_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '发布流水号，形如 REL-yyyyMMddHHmmss-8f3a21c7',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务名',
  `node_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点稳定标识，非IP',
  `version` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '版本号，同一批滚动部署共用',
  `artifact_name` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '部署包文件名',
  `artifact_hash` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '部署包 SHA-256',
  `verifier` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '复核人',
  `description` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '版本说明',
  `status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'RUNNING/SUCCEEDED/FAILED/ROLLED_BACK',
  `backup_path` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '本次备份文件路径，回滚用',
  `detail` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '该节点各步骤结果 JSON（BACKUP/REPLACE/STOP/START/ROLLBACK）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时间',
  `create_user` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '发起人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '完成时间',
  `update_user` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最后更新人',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_release_id`(`release_id` ASC) USING BTREE,
  INDEX `idx_release_lookup`(`service_name` ASC, `node_id` ASC, `create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-部署日志' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_resource_reservation
-- ----------------------------
DROP TABLE IF EXISTS `res_resource_reservation`;
CREATE TABLE `res_resource_reservation`  (
  `id` bigint NOT NULL COMMENT '主键',
  `reservation_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '预留号',
  `decision_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联决策号',
  `task_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务号',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资源服务',
  `node_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点',
  `target_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目标',
  `cpu_cores` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '预留CPU(核)',
  `memory_mb` bigint NOT NULL DEFAULT 0 COMMENT '预留内存(MB)',
  `status` varchar(24) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'HELD' COMMENT 'HELD/DISPATCHING/ACCEPTED/OBSERVED/RELEASED/EXPIRED/FAILED',
  `epoch` bigint NOT NULL DEFAULT 0 COMMENT '调度纪元，集群期启用',
  `held_at` datetime NOT NULL COMMENT '占座时间',
  `expires_at` datetime NOT NULL COMMENT '失效时间',
  `released_at` datetime NULL DEFAULT NULL COMMENT '释放时间',
  `release_reason` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '释放原因',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_reservation_id`(`reservation_id` ASC) USING BTREE,
  INDEX `idx_target_status`(`target_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_decision`(`decision_id` ASC) USING BTREE,
  INDEX `idx_expire`(`status` ASC, `expires_at` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-资源预留' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_service_config
-- ----------------------------
DROP TABLE IF EXISTS `res_service_config`;
CREATE TABLE `res_service_config`  (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资源服务编码，唯一',
  `display_name` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '展示名称',
  `runtime_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'DOCKER' COMMENT 'DOCKER/SYSTEMD/DASK',
  `execution_mode` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'SINGLE' COMMENT 'SINGLE/DASK_SHARED/DASK_DEDICATED',
  `routing_enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否允许资源中心派发新任务',
  `default_cpu_cores` decimal(10, 2) NOT NULL DEFAULT 1.00 COMMENT '默认CPU预算(核)',
  `default_memory_mb` bigint NOT NULL DEFAULT 1024 COMMENT '默认内存预算(MB)',
  `default_disk_mb` bigint NOT NULL DEFAULT 0 COMMENT '默认磁盘预算(MB)',
  `default_duration_seconds` bigint NOT NULL DEFAULT 300 COMMENT '默认预计时长(秒)',
  `max_concurrency` int NOT NULL DEFAULT 1 COMMENT '默认单实例最大并发',
  `min_worker_count` int NULL DEFAULT NULL COMMENT 'Dask最小Worker数',
  `max_worker_count` int NULL DEFAULT NULL COMMENT 'Dask最大Worker数',
  `cluster_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'Dask集群标识',
  `health_check` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '健康检查地址或规则',
  `health_timeout` int NULL DEFAULT NULL COMMENT '健康检查超时(秒)',
  `health_retries` int NULL DEFAULT NULL COMMENT '健康检查重试次数',
  `priority` int NOT NULL DEFAULT 0 COMMENT '多策略命中时的优先级',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `remark` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `target_path` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '部署目标路径',
  `backup_path` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备份路径',
  `start_command` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '启动命令',
  `stop_command` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '停止命令',
  `expected_result` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '健康检查期望结果',
  `auto_rollback` tinyint NULL DEFAULT NULL COMMENT '失败自动回滚',
  `default_runtime_name` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '默认运行时名称',
  `desired_version` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '期望版本',
  `artifact_name` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '制品名称',
  `artifact_hash` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '制品校验值',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_service_name`(`service_name` ASC) USING BTREE,
  INDEX `idx_enabled_routing`(`enabled` ASC, `routing_enabled` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-资源服务配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for res_task_interface_binding
-- ----------------------------
DROP TABLE IF EXISTS `res_task_interface_binding`;
CREATE TABLE `res_task_interface_binding`  (
  `id` bigint NOT NULL COMMENT '主键',
  `service_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '所属资源服务',
  `seq_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'JobInfDto.seqNo，主匹配键',
  `job_api` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '细分键，为空表示该接口下全部API',
  `inf_name` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '接口名称',
  `inf_desc` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '接口描述',
  `dispatch_scene` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'BATCH/OLAP/REPLAY/ETL',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用资源中心派发',
  `retryable` tinyint NOT NULL DEFAULT 0 COMMENT '是否可安全重试（P0契约登记）',
  `idempotent` tinyint NOT NULL DEFAULT 0 COMMENT '结果是否幂等（P0契约登记）',
  `effective_from` datetime NULL DEFAULT NULL COMMENT '生效开始时间',
  `effective_to` datetime NULL DEFAULT NULL COMMENT '生效结束时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_binding`(`seq_no` ASC, `job_api` ASC, `dispatch_scene` ASC) USING BTREE,
  INDEX `idx_service`(`service_name` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资源中枢-任务接口绑定' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rp_approval_limit
-- ----------------------------
DROP TABLE IF EXISTS `rp_approval_limit`;
CREATE TABLE `rp_approval_limit`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `SERIAL_NUMBER` int NOT NULL COMMENT '序号',
  `FUND_SOURCE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资金来源',
  `RP_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联方名称',
  `RP_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联方代码',
  `TRADE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '交易类型',
  `BIZ_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '集中审批业务类型',
  `BIZ_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务部门',
  `LIMIT` decimal(30, 8) NULL DEFAULT NULL COMMENT '额度（万元）',
  `VALID_DATE` date NOT NULL COMMENT '额度生效日期',
  `INVALID_DATE` date NOT NULL COMMENT '额度终止日期',
  `TRADE_PRICE` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '交易价格',
  `PRICING_STRATEGY` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '定价政策',
  `REMARK` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '集中审批额度' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rp_legal_person
-- ----------------------------
DROP TABLE IF EXISTS `rp_legal_person`;
CREATE TABLE `rp_legal_person`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `SERIAL_NUMBER` int NOT NULL COMMENT '序号',
  `GROUP_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名单代码',
  `GROUP_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名单名称',
  `RP_CERT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '证件类型',
  `RP_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联方代码',
  `RP_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联方名称',
  `VALID_DATE` date NOT NULL COMMENT '关联方确认日期',
  `INVALID_DATE` date NOT NULL COMMENT '关联方终止日期',
  `RP_RELATION` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联方关系',
  `MEMBERSHIP_GROUP` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属集团',
  `REG_ADDR` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '注册地址',
  `REMARK` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  `OPERATE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作类型',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '关联方法人名单' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rp_natural_person
-- ----------------------------
DROP TABLE IF EXISTS `rp_natural_person`;
CREATE TABLE `rp_natural_person`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `SERIAL_NUMBER` int NOT NULL COMMENT '序号',
  `GROUP_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名单代码',
  `GROUP_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名单名称',
  `RP_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '姓名',
  `SEX` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '性别',
  `RP_CERT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '证件类型',
  `RP_CODE` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '证件号码',
  `WORK_UNIT` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所在单位',
  `APPOINTMENT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '职务',
  `RP_RELATION` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关联方关系',
  `VALID_DATE` date NOT NULL COMMENT '关联方确认日期',
  `INVALID_DATE` date NOT NULL COMMENT '关联方终止日期',
  `REMARK` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  `OPERATE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作类型',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '关联方自然人名单' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rp_non_credit
-- ----------------------------
DROP TABLE IF EXISTS `rp_non_credit`;
CREATE TABLE `rp_non_credit`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `SERIAL_NUMBER` int NOT NULL COMMENT '序号',
  `RP_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联方名称（全称）',
  `TRADE_CATEGORY` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '交易大类',
  `TRADE_CONTENT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '具体交易内容',
  `TRADE_PRICE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '交易价格',
  `PRICING_PRINCIPLES` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '定价原则',
  `CASH_PS_PAYMENT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '收支方向',
  `PAYMENT_METHOD` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '付款方式',
  `N_ONE_LIMIT` decimal(30, 8) NULL DEFAULT NULL COMMENT 'N+1年额度',
  `N_TWO_LIMIT` decimal(30, 8) NULL DEFAULT NULL COMMENT 'N+2年额度',
  `N_THREE_LIMIT` decimal(30, 8) NULL DEFAULT NULL COMMENT 'N+3年额度',
  `N_TOTAL_LIMIT` decimal(30, 8) NULL DEFAULT NULL COMMENT '三年额度',
  `REMARK` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '三年非授信' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rp_trans_agreement
-- ----------------------------
DROP TABLE IF EXISTS `rp_trans_agreement`;
CREATE TABLE `rp_trans_agreement`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `SERIAL_NUMBER` int NOT NULL COMMENT '序号',
  `AGREEMENT_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '协议编号',
  `FUNDS_SOURCE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资金来源',
  `COUNTER_PARTY` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '对手方名称',
  `VALID_DATE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '合同有效期（开始）',
  `INVALID_DATE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '合同有效期（结束）',
  `TRADE_CATEGORY` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '交易大类',
  `LIMIT` decimal(30, 8) NULL DEFAULT NULL COMMENT '关联交易额度（万元）',
  `REMARK` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  `CREATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '导入类型',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '统一交易协议' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_asset_sub
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_asset_sub`;
CREATE TABLE `rsk_valtbl_asset_sub`  (
  `VAL_DATE` datetime NOT NULL COMMENT '估值日期',
  `PORT_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '组合代码',
  `SUB_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '科目代码',
  `SUB_NAME` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '科目名称',
  `SEC_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '金融产品代码',
  `SECURITY_QUANTITY` decimal(30, 14) NULL DEFAULT NULL COMMENT '证券数量',
  `UNIT_COST` decimal(30, 14) NULL DEFAULT NULL COMMENT '单位成本',
  `SECURITY_COST` decimal(30, 14) NULL DEFAULT NULL COMMENT '证券成本',
  `CTNWR` decimal(30, 14) NULL DEFAULT NULL COMMENT '成本占净值比',
  `MCP` decimal(30, 14) NULL DEFAULT NULL COMMENT '行情收市价',
  `SMV` decimal(30, 14) NULL DEFAULT NULL COMMENT '证券市值',
  `MCR` decimal(30, 14) NULL DEFAULT NULL COMMENT '市值占净值比',
  `VALUE_ADDED` decimal(30, 14) NULL DEFAULT NULL COMMENT '估值增值',
  `SUSPENSION_INFO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '停牌信息',
  `EQUITY_INFO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '权益信息',
  `IMPORT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入方式(MANUAL:手工,AUTO:自动)',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`VAL_DATE`, `PORT_ID`, `SUB_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表资产科目' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_asset_sub_map
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_asset_sub_map`;
CREATE TABLE `rsk_valtbl_asset_sub_map`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '组合资产科目映射编号',
  `NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '映射名称',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表资产科目映射' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_asset_sub_map_dtl
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_asset_sub_map_dtl`;
CREATE TABLE `rsk_valtbl_asset_sub_map_dtl`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '组合资产科目映射编号',
  `SRC_CODE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '源科目代码',
  `TGT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目标科目代码',
  `ALLOW_SUM` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '是否允许汇总(Y:是,N:否)',
  `REMARK` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '描述',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`, `SRC_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表资产科目映射明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_prt_botasset_map
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_prt_botasset_map`;
CREATE TABLE `rsk_valtbl_prt_botasset_map`  (
  `PORT_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '组合代码',
  `SUB_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '科目代码',
  `SUB_NAME` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '科目名称',
  `SUB_CLASS` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '科目类型',
  `ASSET_SOURCE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '资产来源',
  `SEC_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '金融资产代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`PORT_ID`, `SUB_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表组合底层资产映射' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_prt_imp_map
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_prt_imp_map`;
CREATE TABLE `rsk_valtbl_prt_imp_map`  (
  `PORT_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '组合代码',
  `START_ROW` int NOT NULL COMMENT '起始行',
  `SUBJECT_CODE_COL` int NOT NULL COMMENT '科目代码列',
  `STRUCT_MAP_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标结构映射编号',
  `SUMSUB_MAP_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '汇总科目映射编号',
  `ASSET_SUB_MAP_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资产科目映射编号',
  `FILTER_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '过滤器',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`PORT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表组合关联导入映射' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_struct_map
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_struct_map`;
CREATE TABLE `rsk_valtbl_struct_map`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '结构映射编号',
  `NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '映射名称',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表指标结构映射' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_struct_map_dtl
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_struct_map_dtl`;
CREATE TABLE `rsk_valtbl_struct_map_dtl`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '结构映射编号',
  `SRC_COL_INDEX` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '列索引',
  `SRC_COL_DATA_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '列数据类型(STRING:字符,NUMBER:数值,PERCENT:百分比)',
  `TGT_INDEX` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标',
  `REMARK` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '描述',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`, `SRC_COL_INDEX`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表指标结构映射明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_subject
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_subject`;
CREATE TABLE `rsk_valtbl_subject`  (
  `SUB_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '科目代码',
  `SUB_NAME` int NOT NULL COMMENT '科目名称',
  `SUB_TYPE` int NOT NULL COMMENT '科目类型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SUB_CODE`, `SUB_TYPE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值科目表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_sum_asset_sub
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_sum_asset_sub`;
CREATE TABLE `rsk_valtbl_sum_asset_sub`  (
  `VAL_DATE` datetime NOT NULL COMMENT '估值日期',
  `PORT_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '组合代码',
  `SUB_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '科目代码',
  `SECURITY_QUANTITY` decimal(30, 14) NULL DEFAULT NULL COMMENT '证券数量',
  `UNIT_COST` decimal(30, 14) NULL DEFAULT NULL COMMENT '单位成本',
  `SECURITY_COST` decimal(30, 14) NULL DEFAULT NULL COMMENT '证券成本',
  `CTNWR` decimal(30, 14) NULL DEFAULT NULL COMMENT '成本占净值比',
  `MCP` decimal(30, 14) NULL DEFAULT NULL COMMENT '行情收市价',
  `SMV` decimal(30, 14) NULL DEFAULT NULL COMMENT '证券市值',
  `MCR` decimal(30, 14) NULL DEFAULT NULL COMMENT '市值占净值比',
  `VALUE_ADDED` decimal(30, 14) NULL DEFAULT NULL COMMENT '估值增值',
  `SUSPENSION_INFO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '停牌信息',
  `EQUITY_INFO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '权益信息',
  `IMPORT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入方式(MANUAL:手工,AUTO:自动)',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`VAL_DATE`, `PORT_ID`, `SUB_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表资产汇总科目' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_sumsub_map
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_sumsub_map`;
CREATE TABLE `rsk_valtbl_sumsub_map`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '结构映射编号',
  `NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '映射名称',
  `TRIM_CHARS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '清理字符',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表汇总科目映射' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rsk_valtbl_sumsub_map_dtl
-- ----------------------------
DROP TABLE IF EXISTS `rsk_valtbl_sumsub_map_dtl`;
CREATE TABLE `rsk_valtbl_sumsub_map_dtl`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '汇总科目映射编号',
  `SUM_CODE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目标汇总科目代码',
  `SUM_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '源汇总科目名称',
  `HAS_NEXT_INDEX` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '是否有下一列指标(Y:是,N:否)',
  `NEXT_INDEX_TYPE` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '下一指标数据类型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`, `SUM_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '估值表汇总科目映射明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sequence_generator_table
-- ----------------------------
DROP TABLE IF EXISTS `sequence_generator_table`;
CREATE TABLE `sequence_generator_table`  (
  `SEQ_NO` bigint NOT NULL AUTO_INCREMENT,
  `stub` varchar(32) CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL,
  PRIMARY KEY (`SEQ_NO`) USING BTREE,
  UNIQUE INDEX `stub_UNIQUE`(`stub` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = latin1 COLLATE = latin1_swedish_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_class_info
-- ----------------------------
DROP TABLE IF EXISTS `st_class_info`;
CREATE TABLE `st_class_info`  (
  `CODE` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点名称',
  `PARENT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '父级节点(顶级默认空,其他为父级)',
  `LEVEL` int NOT NULL COMMENT '所在层级(顶级默认0，子节点依次+1)',
  `CLASS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '所属分类（01产品分类，02资产分类）',
  `TYPE_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '类型代码(01 节点、02 文件夹)',
  `ORDER_NO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '同级序号',
  `TAG_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签key(外键)',
  `IS_EDITABLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'Y' COMMENT '是否可编辑（默认Y）',
  `IS_LEAF` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否叶子节点',
  `IS_ENABLED` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'Y' COMMENT '是否启用(默认Y)',
  `IS_SHOW` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'Y' COMMENT '是否可见(默认Y)',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `TAG_GROUP` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签组',
  PRIMARY KEY (`CODE`) USING BTREE,
  INDEX `fk_tag_id`(`TAG_ID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测资产分类/产品分类配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_custom_tag
-- ----------------------------
DROP TABLE IF EXISTS `st_custom_tag`;
CREATE TABLE `st_custom_tag`  (
  `TAG_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签key',
  `TAG_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签name',
  `TAG_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签分类(产品/资产/机构/…)',
  `TAG_ATTR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签属性(静态/动态)',
  `EXE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '生成方式(规则/自定义SQL)',
  `EXPR` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签表达式(基础标签按规则组合/SQL)',
  `TAG_SUB_TYPE` int NULL DEFAULT NULL COMMENT '标签子分类(枚举值，子分类支持多种，按分类筛选时，包含该分类的标签都显示)',
  `IS_ENABLED` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '1' COMMENT '是否启用（不启用的标签无需计算）',
  `IS_PUBLIC` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '1' COMMENT '公有/私有',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TAG_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '自定义标签库' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_ind
-- ----------------------------
DROP TABLE IF EXISTS `st_ind`;
CREATE TABLE `st_ind`  (
  `IND_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标编号',
  `FATHER_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标父级编号',
  `IND_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标名称',
  `IND_DESC` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标描述',
  `IND_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标类型(产品层/资产层指标)',
  `IND_CLASSIFY` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标分类(枚举值IND_CLASSIFY（01：内置指标库指标，02：动态指标 03：新定义指标 04 内置计算指标）动态指标根据资产分类动态生成)',
  `ASSET_DIM_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '维度代码',
  `COND_CONFIG_FLAG` tinyint(1) NULL DEFAULT 0 COMMENT '是否按条件配置：0-否，1-是',
  `CALC_FORMULA` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '计算公式(固定指标可能没有)',
  `CALC_FORMULA_PROTO` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `IS_DIVIDE_DEGREE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否区分轻中重度',
  `IND_CLAC_ORDER` int NULL DEFAULT NULL COMMENT '新指标计算顺序',
  `ST_OBJECT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '压测对象类型(字典：STT_OBJECT_TYPE 枚举值（净值压测、流动性压测、影子价值压测）)',
  `IND_VALUE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标结果类型(文本、数字、日期类型)',
  `IND_DATE_FOMART` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标日期格式(日期格式化)',
  `IND_NUM_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标数字类型(数值、百分比、金额等)',
  `IND_NUM_FOMART` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标数字格式(几位小数)',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`IND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测指标定义表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_ind_sub
-- ----------------------------
DROP TABLE IF EXISTS `st_ind_sub`;
CREATE TABLE `st_ind_sub`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `IND_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标编号',
  `FATHER_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标父级编号',
  `COND_EXP` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '条件表达式',
  `COND_EXP_PROTO` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '条件表达式原型',
  `SUP_OPERATOR` varchar(6) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '比较符',
  `THRESHOLD` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '阈值',
  `THRESHOLD_PROTO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '阈值原型',
  `CALC_FORMULA_TRUE` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '计算公式（true）',
  `CALC_FORMULA_TRUE_PROTO` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '计算公式（true）原型',
  `CALC_FORMULA_FALSE` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '计算公式（false）',
  `CALC_FORMULA_FALSE_PROTO` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '计算公式（true）原型',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE,
  INDEX `IDX_ST_IND_SUB_IND_ID`(`IND_ID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测指标定义附属表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_ind_template
-- ----------------------------
DROP TABLE IF EXISTS `st_ind_template`;
CREATE TABLE `st_ind_template`  (
  `IND_TMPL_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标模版编号',
  `IND_TMPL_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标模版名称(重复名称检验)',
  `IS_DEFAULT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '是否默认模版(指标模版仅有一个默认模版)',
  `IS_ASSET_SHOW` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '是否输出资产层指标(字典：YES_OR_NO,是/否)',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`IND_TMPL_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '输出指标模版表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_ind_template_map
-- ----------------------------
DROP TABLE IF EXISTS `st_ind_template_map`;
CREATE TABLE `st_ind_template_map`  (
  `TMPL_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `IND_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标编号',
  `IND_SOURCE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标来源：0-产品要素tab，\r\n1-资产要素tab，2-\r\n压测指标tab',
  `API_SOURCE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '内置指标库指标（0-产品要素tab，1-资产要素tab）取值来源',
  `ORDER_NO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标显示顺序(同一模版内同一压测对象下不可重复)',
  `IND_TMPL_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标模版编号',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TMPL_ID`, `IND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '模版指标关系映射表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_ind_trend
-- ----------------------------
DROP TABLE IF EXISTS `st_ind_trend`;
CREATE TABLE `st_ind_trend`  (
  `IND_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标编号',
  `IND_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标名称',
  `IND_DESC` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标描述',
  `IND_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标类型(产品层/资产层指标)',
  `ST_OBJECT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '压测对象类型(字典：STT_OBJECT_TYPE 枚举值（净值压测、流动性压测、影子价值压测）)',
  `STRESS_TYPE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '加压类型，01-加压，02-不加压',
  `IS_DIVIDE_DEGREE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否区分轻中重度',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`IND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测动态指标表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_liq_coef
-- ----------------------------
DROP TABLE IF EXISTS `st_liq_coef`;
CREATE TABLE `st_liq_coef`  (
  `COEF_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流动性系数代码',
  `COEF_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流动性系数名称(重复名称检验)',
  `LIGHT_CASH_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '变现轻度类型(新增字典：ST_CASH_TYPE(枚举值：无/压测轻度/压测中度/压测重度))',
  `MIDDLE_CASH_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '变现中度类型',
  `HEAVY_CASH_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '变现重度类型',
  `ASSET_DIM_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '维度代码(显示流动性资产分类标签树(流动性叶子节点的上级)',
  `IS_DIFF_TERM` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '是否区分期限(字典：YES_OR_NO,是/否，默认否)',
  `TERM_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '期限分类(新增字典：ST_TERM_TYPE，是否区分期限为是，存入多个枚举值，目前默认两个，支持扩展(期限超过产品下一开放日，期限在产品下一开放日),为否，则为枚举值：无)',
  `VERSON_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '版本名称',
  `LIGHT_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '轻度值',
  `MIDDLE_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '中度值',
  `HEAVY_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '重度值',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`COEF_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流动性系数配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_liq_coef_dtl
-- ----------------------------
DROP TABLE IF EXISTS `st_liq_coef_dtl`;
CREATE TABLE `st_liq_coef_dtl`  (
  `COEF_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流动性系数代码',
  `ASSET_DIM_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '节点代码(显示流动性资产分类标签树(叶子节点))',
  `TERM_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '期限分类',
  `LIGHT_VALUE` decimal(30, 14) NOT NULL COMMENT '轻度值',
  `MIDDLE_VALUE` decimal(30, 14) NOT NULL COMMENT '中度值',
  `HEAVY_VALUE` decimal(30, 14) NOT NULL COMMENT '重度值',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`COEF_ID`, `ASSET_DIM_CODE`, `TERM_TYPE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '流动性系数明细表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_para_conf
-- ----------------------------
DROP TABLE IF EXISTS `st_para_conf`;
CREATE TABLE `st_para_conf`  (
  `PARA_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数代码',
  `PARA_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数名称',
  `PARA_TYPE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数类型(信用/市场)',
  `FACTOR_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子类型(无、损失率、指数、收益率曲线、汇率)',
  `FACTOR_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '因子代码',
  `LIGHT_VALUE` decimal(30, 14) NOT NULL COMMENT '轻度值',
  `MIDDLE_VALUE` decimal(30, 14) NOT NULL COMMENT '中度值',
  `HEAVY_VALUE` decimal(30, 14) NOT NULL COMMENT '重度值',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `GROUP_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分组 id',
  `SORT_NO` int NULL DEFAULT NULL COMMENT '序号',
  `GROUP_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分组名称',
  `UNIT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '单位',
  `DIGIT` int NULL DEFAULT NULL COMMENT '小数位数',
  PRIMARY KEY (`PARA_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测参数库' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_para_conf_group
-- ----------------------------
DROP TABLE IF EXISTS `st_para_conf_group`;
CREATE TABLE `st_para_conf_group`  (
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `GROUP_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分组 id',
  `SORT_NO` int NOT NULL COMMENT '排序号',
  `GROUP_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分组名',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 12 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景参数分组' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_port_redeem_conf
-- ----------------------------
DROP TABLE IF EXISTS `st_port_redeem_conf`;
CREATE TABLE `st_port_redeem_conf`  (
  `TMPL_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景模版代码',
  `REDEEM_RATIO_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '赎回比例方式',
  `PARA_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数代码(03 产品标签树叶子节点,01,02自动生成参数)',
  `PARAM_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数名称',
  `LIGHT_VALUE` decimal(30, 14) NOT NULL COMMENT '轻度值',
  `MIDDLE_VALUE` decimal(30, 14) NOT NULL COMMENT '中度值',
  `HEAVY_VALUE` decimal(30, 14) NOT NULL COMMENT '重度值',
  `LIGHT_VALUE_OTR` decimal(30, 14) NULL DEFAULT NULL COMMENT '轻度值（其他风险参数）',
  `MIDDLE_VALUE_OTR` decimal(30, 14) NULL DEFAULT NULL COMMENT '中度值（其他风险参数）',
  `HEAVY_VALUE_OTR` decimal(30, 14) NULL DEFAULT NULL COMMENT '重度值（其他风险参数）',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `PARA_TYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT '参数类型',
  PRIMARY KEY (`TMPL_ID`, `REDEEM_RATIO_TYPE`, `PARA_CODE`, `PARA_TYPE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '赎回比例配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_scene_conf
-- ----------------------------
DROP TABLE IF EXISTS `st_scene_conf`;
CREATE TABLE `st_scene_conf`  (
  `SCENE_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景编号',
  `SCENE_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景名称(重复名称检验)',
  `TMPL_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景模版编号(外键，确定使用哪个情景模版)',
  `IND_TMPL_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标模版编号(外键，确定输出哪些指标)',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SCENE_ID`) USING BTREE,
  INDEX `fk_tmpl_id`(`TMPL_ID` ASC) USING BTREE,
  INDEX `fk_tmpl_code`(`IND_TMPL_CODE` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_scene_ind_limit
-- ----------------------------
DROP TABLE IF EXISTS `st_scene_ind_limit`;
CREATE TABLE `st_scene_ind_limit`  (
  `SCENE_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景ID',
  `IND_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标代码',
  `LIGHT_VALUE_LIMIT` decimal(30, 14) NOT NULL COMMENT '轻度阈值',
  `MIDDLE_VALUE_LIMIT` decimal(30, 14) NOT NULL COMMENT '中度阈值',
  `HEAVY_VALUE_LIMIT` decimal(30, 14) NOT NULL COMMENT '重度阈值',
  `EXPR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '比较符',
  `EXPR_UNIT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '比较符单位',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SCENE_ID`, `IND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景指标关系映射表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_scene_para_cus_conf
-- ----------------------------
DROP TABLE IF EXISTS `st_scene_para_cus_conf`;
CREATE TABLE `st_scene_para_cus_conf`  (
  `SCENE_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景编号',
  `KEY` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'KEY值',
  `KEY_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'KEY分类(01.参数  02.流动性风险参数 04.赎回方式_个人赎回比例 05.赎回方式_机构赎回比例 06：赎回方式_净赎回率赎回比例 07.赎回方式_按产品类型赎回比例 08.流动性系数_资产分类节点_期限超过产品下一开放日 09.流动性系数_资产分类节点_期限在产品下一开放日 10.流动性系数_资产分类节点_不区分期限)',
  `LIGHT_VALUE` decimal(30, 14) NOT NULL COMMENT '轻度值',
  `MIDDLE_VALUE` decimal(30, 14) NOT NULL COMMENT '中度值',
  `HEAVY_VALUE` decimal(30, 14) NOT NULL COMMENT '重度值',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SCENE_ID`, `KEY`, `KEY_TYPE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景参数自定义表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_scene_template
-- ----------------------------
DROP TABLE IF EXISTS `st_scene_template`;
CREATE TABLE `st_scene_template`  (
  `TMPL_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景模版代码',
  `TMPL_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景模版名称',
  `ST_OBJECT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '压测对象类型(新增字典：ST_OBJECT_TYPE 枚举值（净值压测、流动性压测、影子价值压测），可多选)',
  `COEF_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '流动性系数(含流动性压测,才显示（外键）)',
  `IS_LIQ_COEF_SHOW` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否输出流动性系数表(字典：YES_OR_NO,是/否)',
  `IS_PRESSURIZE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '市场风险是否基于信用风险加压(字典：YES_OR_NO,是/否)',
  `RISK_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '风险类型(至少包含一种，支持多选(可配置多种风险类型，具体配置在情景模版配置明细表))',
  `REDEEM_RATIO_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '赎回比例方式(新增字典：ST_REDEEM_RATIO_TYPE（枚举值：01 个人/机构投资者赎回比例,02 净赎回率,03 按产品类型）)',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `VERSION_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `IS_ASSET_SHOW` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否输出资产层指标(字典：YES_OR_NO,是/否)',
  `IS_USE_LIQ_RISK_PARAM` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否使用流动性风险参数',
  `IS_USE_OTR_RISK_PARAM` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否使用其他风险参数',
  PRIMARY KEY (`TMPL_ID`) USING BTREE,
  INDEX `fk_coef_id`(`COEF_ID` ASC) USING BTREE,
  CONSTRAINT `fk_coef_id` FOREIGN KEY (`COEF_ID`) REFERENCES `st_liq_coef` (`COEF_ID`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景模版主配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_scene_template_dtl
-- ----------------------------
DROP TABLE IF EXISTS `st_scene_template_dtl`;
CREATE TABLE `st_scene_template_dtl`  (
  `TMPL_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景模版代码',
  `ASSET_DIM_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资产分类(资产标签节点代码)',
  `RISK_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '风险类型',
  `PARA_CODE` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '风险参数',
  `CALC_FORMULA` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '公式',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TMPL_ID`, `ASSET_DIM_CODE`, `RISK_TYPE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景模版配置明细表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_static_factor
-- ----------------------------
DROP TABLE IF EXISTS `st_static_factor`;
CREATE TABLE `st_static_factor`  (
  `FACTOR_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子代码',
  `FACTOR_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子名称',
  `FACTOR_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子类型、指数/曲线/...',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`FACTOR_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测静态因子库' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_stress_his_scene_param
-- ----------------------------
DROP TABLE IF EXISTS `st_stress_his_scene_param`;
CREATE TABLE `st_stress_his_scene_param`  (
  `TEST_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '压力测试代码',
  `TEST_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '压力测试名称',
  `SCENE_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景编号',
  `KEY` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'KEY值（可为空）',
  `KEY_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'KEY分类(01:参数, 02:流动性风险参数, ...)',
  `IND_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标代码（可为空）',
  `EXPR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '比较符（可为空）',
  `EXPR_UNIT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '比较符单位（可为空）',
  `LIGHT_VALUE` decimal(30, 14) NOT NULL DEFAULT 0.00000000000000 COMMENT '轻度值',
  `MIDDLE_VALUE` decimal(30, 14) NOT NULL DEFAULT 0.00000000000000 COMMENT '中度值',
  `HEAVY_VALUE` decimal(30, 14) NOT NULL DEFAULT 0.00000000000000 COMMENT '重度值',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TEST_ID`, `SCENE_ID`, `KEY`, `KEY_TYPE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '报告历史情景参数表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_stress_scene
-- ----------------------------
DROP TABLE IF EXISTS `st_stress_scene`;
CREATE TABLE `st_stress_scene`  (
  `TEST_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '压力测试代码',
  `TEST_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '压力测试名称',
  `SCENE_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景编号',
  `ANALYSIS_VDATE` datetime NULL DEFAULT NULL COMMENT '分析开始日期',
  `ANALYSIS_MDATE` datetime NULL DEFAULT NULL COMMENT '分析截止日期',
  `BASE_DATE` datetime NOT NULL COMMENT '基准日期',
  `TEST_DATE` datetime NULL DEFAULT NULL COMMENT '执行日期',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '执行开始时间',
  `FINISHED_TIME` datetime NULL DEFAULT NULL COMMENT '执行结束时间',
  `EXE_STATUS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行状态',
  `DATAERROR_FLAG` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据处理标志',
  `IS_LM` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否超限',
  `PENETRATE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否穿透',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TEST_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_stress_scene_limit
-- ----------------------------
DROP TABLE IF EXISTS `st_stress_scene_limit`;
CREATE TABLE `st_stress_scene_limit`  (
  `IND_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标ID',
  `IND_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标名称',
  `PORT_ID` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '产品ID',
  `PORT_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '产品名称',
  `LEVEL` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '程度',
  `PORT_IND_VALUE` decimal(30, 14) NOT NULL COMMENT '产品指标值',
  `LIMIT_VALUE` decimal(30, 14) NOT NULL COMMENT '阈值',
  `TEST_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '报告名称',
  `TEST_ID` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '报告编号',
  `SCENE_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景名称',
  `SCENE_ID` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景编号',
  `BASE_DATE` datetime NOT NULL COMMENT '基准日期',
  `EXPR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '比较符',
  `EXPR_UNIT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '比较符单位',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 168 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测超限情况总览' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_text_template
-- ----------------------------
DROP TABLE IF EXISTS `st_text_template`;
CREATE TABLE `st_text_template`  (
  `TEXT_TMPL_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '文本模版编号',
  `TEXT_TMPL_NAME` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '文本模版名称',
  `TEXT_TMPL_CONTENT` text CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '文本模版内容',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TEXT_TMPL_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测文本模版表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_tmpl_ind_limit_rel
-- ----------------------------
DROP TABLE IF EXISTS `st_tmpl_ind_limit_rel`;
CREATE TABLE `st_tmpl_ind_limit_rel`  (
  `TMPL_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景模版代码',
  `TMPL_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景模版名称',
  `IND_ID` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标代码',
  `IND_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标名称',
  `IND_DESC` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标描述',
  `EXPR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '比较符',
  `EXPR_UNIT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '比较符单位',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TMPL_ID`, `IND_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测模板指标关系表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_var_template
-- ----------------------------
DROP TABLE IF EXISTS `st_var_template`;
CREATE TABLE `st_var_template`  (
  `TMPL_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '模板ID',
  `TMPL_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT 'VAR模板名称',
  `VERSION_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '版本ID',
  `ST_OBJECT_TYPE` varchar(20) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '计算对象类型',
  `IS_DEFAULT` char(1) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT '0' COMMENT '是否默认模板(0-否,1-是)',
  `REMARK` varchar(500) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '备注',
  `CREATE_TIME` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_TIME` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `CREATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '创建人',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`TMPL_ID`) USING BTREE,
  UNIQUE INDEX `UK_TMPL_NAME`(`TMPL_NAME` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_general_ci COMMENT = 'VAR模板主表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for st_var_template_config
-- ----------------------------
DROP TABLE IF EXISTS `st_var_template_config`;
CREATE TABLE `st_var_template_config`  (
  `CONFIG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '配置ID',
  `TMPL_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '模板ID',
  `ASSET_CLASS_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '资产分类ID',
  `FACTOR_TYPE` varchar(20) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '因子类型(ZS-指数,SYLQX-收益率曲线)',
  `FACTOR_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '因子ID',
  `REMARK` varchar(500) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '备注',
  `CREATE_TIME` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_TIME` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `CREATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '创建人',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`CONFIG_ID`) USING BTREE,
  INDEX `IDX_TMPL_ID`(`TMPL_ID` ASC) USING BTREE,
  INDEX `IDX_ASSET_CLASS_ID`(`ASSET_CLASS_ID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_general_ci COMMENT = 'VAR模板配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stl_fin_product_acct
-- ----------------------------
DROP TABLE IF EXISTS `stl_fin_product_acct`;
CREATE TABLE `stl_fin_product_acct`  (
  `FINPROD_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '金融产品代码',
  `FINPROD_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '金融产品类型（估值核算），债券、理财产品、基金、理财产品模板、理财产品分层',
  `FINPROD_TYPE2` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '金融产品类型（投管分类），债券、理财产品、基金、理财产品模板、理财产品分层',
  `ACCT_NO` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '账户账号，存网点账号',
  `CCY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '币种',
  `ACCT_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '账户类型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `REMARK` varchar(250) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '备注',
  `CASH_ID` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '现金流代码，对应费用在现金流表里的代码',
  PRIMARY KEY (`FINPROD_ID`, `ACCT_NO`, `CCY`, `ACCT_TYPE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '金融产品账户表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_factor
-- ----------------------------
DROP TABLE IF EXISTS `stt_factor`;
CREATE TABLE `stt_factor`  (
  `FTR_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子代码',
  `FTR_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '因子名称',
  `FTR_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '因子类型，数据字典[因子类型]',
  `FTR_VALUE_STRUCT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '因子值结构，数据字典[值结构]',
  `VALUE_EXE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '值处理方式，数据字典[值处理方式]',
  `IS_VISIBLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否展示',
  `EFF_STATUS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '启用状态',
  `IS_ALL_USEABLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否全可用',
  `REMARK` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`FTR_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '因子' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_factor_static
-- ----------------------------
DROP TABLE IF EXISTS `stt_factor_static`;
CREATE TABLE `stt_factor_static`  (
  `FTR_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '因子代码',
  `FTR_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '因子名称',
  `FTR_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '因子静态类型 A 信用债违约率 B债券收益率曲线上移幅度（信用债）（BP） C 债券收益率曲线上移幅度（信用债）（BP） D 综合情景',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `LIGHT_VALUE` decimal(30, 14) NULL DEFAULT NULL,
  `MEDIUM_VALUE` decimal(30, 14) NULL DEFAULT NULL,
  `HEAVY_VALUE` decimal(30, 14) NULL DEFAULT NULL,
  `ITEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `ITEM_CODE2` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  PRIMARY KEY (`FTR_ID`, `FTR_TYPE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '因子' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_factor_tips
-- ----------------------------
DROP TABLE IF EXISTS `stt_factor_tips`;
CREATE TABLE `stt_factor_tips`  (
  `FTR_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子代码',
  `TIPS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数代码',
  `TIPS_VALUE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签值',
  `DICT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字典代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`FTR_ID`, `TIPS_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '因子标签' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_mapping
-- ----------------------------
DROP TABLE IF EXISTS `stt_mapping`;
CREATE TABLE `stt_mapping`  (
  `MAPPING_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '映射代码',
  `TGT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目标代码',
  `TGT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目标类型',
  `TGT_VALUE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目标值',
  `DICT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字典代码',
  `REMARK` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数说明',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`MAPPING_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '类型映射' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_mapping_det
-- ----------------------------
DROP TABLE IF EXISTS `stt_mapping_det`;
CREATE TABLE `stt_mapping_det`  (
  `DET_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '明细代码',
  `MAPPING_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '映射代码',
  `SOUCE_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '源代码',
  `SOUCE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '源类型',
  `SOUCE_VALUE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '源值',
  `DICT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字典代码',
  `LEVEL` int NOT NULL COMMENT '级别',
  `F_DET_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '父明细代码',
  `REMARK` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数说明',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`DET_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '类型映射明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_scene
-- ----------------------------
DROP TABLE IF EXISTS `stt_scene`;
CREATE TABLE `stt_scene`  (
  `SCENE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景代码',
  `SCENE_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '情景名称',
  `START_DATE` datetime NULL DEFAULT NULL COMMENT '有效区间开始',
  `END_DATE` datetime NULL DEFAULT NULL COMMENT '有效区间结束',
  `IS_EVENT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否事件',
  `EVENT_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '事件代码',
  `SCENE_TPML_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '情景模板代码',
  `IS_TMPL` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否模板',
  `EFF_STATUS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '启用状态',
  `IS_ALL_USEABLE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否全可用',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `REMARK` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `SCENE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '情景类型',
  PRIMARY KEY (`SCENE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_scene_factor
-- ----------------------------
DROP TABLE IF EXISTS `stt_scene_factor`;
CREATE TABLE `stt_scene_factor`  (
  `SCENE_FTR_ID` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景因子代码',
  `SCENE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景代码',
  `FTR_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子代码',
  `FTR_VALUE_STRUCT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '因子值结构，数据字典[值结构]',
  `FTR_VALUE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '因子值',
  `FTR_VALUE_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '因子值类型，数据字典[参数类型]',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SCENE_FTR_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景因子' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_scene_lmh
-- ----------------------------
DROP TABLE IF EXISTS `stt_scene_lmh`;
CREATE TABLE `stt_scene_lmh`  (
  `SCENE_FTR_ID` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景因子代码',
  `SCENE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景代码',
  `FTR_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子代码',
  `LIGHT_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '轻度',
  `MEDIUM_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '中度',
  `HEAVY_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '重度',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SCENE_FTR_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '轻中重度因子值' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_scene_matrix_add
-- ----------------------------
DROP TABLE IF EXISTS `stt_scene_matrix_add`;
CREATE TABLE `stt_scene_matrix_add`  (
  `SCENE_FTR_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景因子代码',
  `SCENE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景代码',
  `S_POINT` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '原点',
  `VALUE_1` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值1(AAA+)',
  `VALUE_2` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值2(AAA)',
  `VALUE_3` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值3(AAA-)',
  `VALUE_4` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值4(AA+)',
  `VALUE_5` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值5(AA)',
  `VALUE_6` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值6(AA-)',
  `VALUE_7` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值7(A+)',
  `VALUE_8` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值8(A)',
  `VALUE_9` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值9(A-)',
  `VALUE_10` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值10(BBB+)',
  `VALUE_11` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值11(BBB)',
  `VALUE_12` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值12(BBB-)',
  `VALUE_13` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值13(BB+)',
  `VALUE_14` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值14(BB)',
  `VALUE_15` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值15(BB-)',
  `VALUE_16` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值16(B+)',
  `VALUE_17` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值17(B)',
  `VALUE_18` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值18(B-)',
  `VALUE_19` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值19(CCC+)',
  `VALUE_20` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值20(CCC)',
  `VALUE_21` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值21(CCC-)',
  `VALUE_22` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值22(CC+)',
  `VALUE_23` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值23(CC)',
  `VALUE_24` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值24(CC-)',
  `VALUE_25` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值25(C+)',
  `VALUE_26` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值26(C)',
  `VALUE_27` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值27(C-)',
  `VALUE_28` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值28(D)',
  `VALUE_29` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值29',
  `VALUE_30` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值30',
  `VALUE_31` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值31',
  `VALUE_32` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值32（PD）',
  `VALUE_33` decimal(30, 14) NULL DEFAULT NULL COMMENT '补充值33（LGD）',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SCENE_FTR_ID`, `S_POINT`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '矩阵因子值扩展表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_scene_suit
-- ----------------------------
DROP TABLE IF EXISTS `stt_scene_suit`;
CREATE TABLE `stt_scene_suit`  (
  `SEQ_NO` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '流水号',
  `SCENE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景代码',
  `PARAM_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数代码',
  `PARAM_VALUE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数值',
  `LEVEL` int NULL DEFAULT NULL COMMENT '级别',
  `DICT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字典代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景适用' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_scene_tips
-- ----------------------------
DROP TABLE IF EXISTS `stt_scene_tips`;
CREATE TABLE `stt_scene_tips`  (
  `SCENE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景代码',
  `TIPS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数代码',
  `TIPS_VALUE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签值',
  `DICT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字典代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SCENE_ID`, `TIPS_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景标签' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_scene_view
-- ----------------------------
DROP TABLE IF EXISTS `stt_scene_view`;
CREATE TABLE `stt_scene_view`  (
  `SCENE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景代码',
  `PAGE_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '画面ID',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SCENE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '情景展示配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_script_log
-- ----------------------------
DROP TABLE IF EXISTS `stt_script_log`;
CREATE TABLE `stt_script_log`  (
  `LOG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '日志ID',
  `SCRIPT_NAME` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '脚本、包+函数、存储过程等的名称',
  `PAGE_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '画面代码',
  `ELEMENT_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '要素代码',
  `SCRIPT_PARAMS` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '参数，写成json格式',
  `START_TIME` datetime NOT NULL COMMENT '脚本（函数、过程）执行开始时间',
  `LOG_INFO` text CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '日志信息',
  `LOG_DETAIL_INFO` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '日志明细信息（如具体的SQL代码段，查询结果数据）',
  `INFO_TYPE` char(1) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '日志类型：0:debug 1:info 2:warning 3:error',
  `SCRIPT_LINE` int NULL DEFAULT NULL COMMENT '写入日志语句在SQL脚本中的代码行数',
  `SQL_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据库错误代码',
  `SQL_ERRM` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '数据库错误消息',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `ANCESTORS_NAME` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '祖宗们的名字（太爷爷、爷爷、爸爸调用层级关系）',
  `BUSINESS_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT 'N',
  `BUSINESS_TYPE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT 'N',
  PRIMARY KEY (`LOG_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '邮储压力测试脚本日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_stress_inddata
-- ----------------------------
DROP TABLE IF EXISTS `stt_stress_inddata`;
CREATE TABLE `stt_stress_inddata`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标值代码',
  `TEST_ID` varchar(40) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '模板代码',
  `OBJECT_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '对象代码',
  `ELEMENT_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '元素代码',
  `SCENE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '情景代码',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标代码',
  `VALUE_STRUCT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '指标值结构，数据字典【值结构】',
  `VALUE` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '指标值',
  `VALUE_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '指标值类型，数据字典【参数类型】',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `FLOWASSET_TYPE` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '流动性资产类型，用于区分一二级流动性资产明细指标',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '压测指标值' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_stress_indicator
-- ----------------------------
DROP TABLE IF EXISTS `stt_stress_indicator`;
CREATE TABLE `stt_stress_indicator`  (
  `SEQ_NO` varchar(40) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '压测指标代码',
  `BUSI_ID` varchar(40) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '业务代码',
  `IND_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标代码',
  `MODEL_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '模型代码',
  `STT_BUSI_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '压测业务类型，数据字典【压测业务类型】',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '压测指标' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_stress_layering
-- ----------------------------
DROP TABLE IF EXISTS `stt_stress_layering`;
CREATE TABLE `stt_stress_layering`  (
  `TEST_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '模板代码',
  `LEVEL` int NOT NULL COMMENT '级别',
  `PARAM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TEST_ID`, `LEVEL`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '压测层级' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_stress_scene
-- ----------------------------
DROP TABLE IF EXISTS `stt_stress_scene`;
CREATE TABLE `stt_stress_scene`  (
  `BUSI_ID` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务代码',
  `SCENE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '情景代码',
  `STT_BUSI_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '压测业务类型，数据字典[压测业务类型]',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`BUSI_ID`, `SCENE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测情景' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_stress_suit
-- ----------------------------
DROP TABLE IF EXISTS `stt_stress_suit`;
CREATE TABLE `stt_stress_suit`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '流水号',
  `BUSI_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '业务代码',
  `STT_BUSI_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '压测业务类型，数据字典【压测业务类型】',
  `PARAM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数代码',
  `PARAM_VALUE` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '参数值',
  `LEVEL` int NULL DEFAULT NULL COMMENT '级别',
  `DICT_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '字典代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '压测对象属性' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_stress_test
-- ----------------------------
DROP TABLE IF EXISTS `stt_stress_test`;
CREATE TABLE `stt_stress_test`  (
  `TEST_ID` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模板代码',
  `TEST_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '压力测试名称',
  `TMPL_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模板代码',
  `ANALYSIS_VDATE` date NULL DEFAULT NULL COMMENT '分析开始日期',
  `ANALYSIS_MDATE` date NULL DEFAULT NULL COMMENT '分析结束日期',
  `BASE_DATE` date NULL DEFAULT NULL COMMENT '基准日期',
  `TEST_DATE` date NULL DEFAULT NULL COMMENT '执行日期',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '执行开始时间',
  `FINISHED_TIME` datetime NULL DEFAULT NULL COMMENT '执行完成时间',
  `EXE_STATUS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行状态',
  `REMARK` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `DATAERROR_FLAG` varchar(5) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '02' COMMENT '数据异常处理标识:01置为0,02置为null,默认02',
  PRIMARY KEY (`TEST_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压力测试' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_stress_tips
-- ----------------------------
DROP TABLE IF EXISTS `stt_stress_tips`;
CREATE TABLE `stt_stress_tips`  (
  `TMPL_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模板代码',
  `TIPS_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数代码',
  `TIPS_VALUE` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签值',
  `DICT_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字典代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TMPL_ID`, `TIPS_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压测模板标签' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_stress_tmpl
-- ----------------------------
DROP TABLE IF EXISTS `stt_stress_tmpl`;
CREATE TABLE `stt_stress_tmpl`  (
  `TMPL_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模板代码',
  `TMPL_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模板名称',
  `EFF_STATUS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '启用状态',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TMPL_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压力测试模板' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_stress_view
-- ----------------------------
DROP TABLE IF EXISTS `stt_stress_view`;
CREATE TABLE `stt_stress_view`  (
  `TMPL_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '模板代码',
  `PAGE_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '画面ID',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TMPL_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '压测展示配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stt_test_obj
-- ----------------------------
DROP TABLE IF EXISTS `stt_test_obj`;
CREATE TABLE `stt_test_obj`  (
  `TEST_ID` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模板代码',
  `OBJECT_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '压测对象',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`TEST_ID`, `OBJECT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '压力对象' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sttc_systemparameter
-- ----------------------------
DROP TABLE IF EXISTS `sttc_systemparameter`;
CREATE TABLE `sttc_systemparameter`  (
  `PARACODE` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `PARANAME` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARAVALUE` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `REMARK` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `INSERTTIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `INSERTUSER` varchar(12) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E',
  PRIMARY KEY (`PARACODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统日期表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sub_org
-- ----------------------------
DROP TABLE IF EXISTS `sub_org`;
CREATE TABLE `sub_org`  (
  `ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUPTOTORG` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 71 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_dimension_config
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_dimension_config`;
CREATE TABLE `sys_batch_dimension_config`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组实例ID',
  `DIMENSION_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '维度名',
  `PRI` int NULL DEFAULT NULL COMMENT '优先级',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '维度设置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_dimension_value
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_dimension_value`;
CREATE TABLE `sys_batch_dimension_value`  (
  `GROUP_INS_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组实例ID',
  `DIMENSION_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '维度名',
  `DIMENSION_VALUE` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '优先级',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`GROUP_INS_SEQ_NO`, `DIMENSION_SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '维度值表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_exec_info
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_exec_info`;
CREATE TABLE `sys_batch_exec_info`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务执行信息ID',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `BATCH_EXEDETAIL_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务组执行ID',
  `TASK_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务代码',
  `BEAN_NAME` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT 'Service别名',
  `EXECUTE_DATE` datetime NOT NULL COMMENT '批处理开始日',
  `TASK_STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '执行状态（UNR：未执行,RUN：执行中,END：正常结束，EXP：异常结束）',
  `START_MODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '启动模式',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务执行信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_exec_log
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_exec_log`;
CREATE TABLE `sys_batch_exec_log`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务执行信息ID',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `BATCH_EXEDETAIL_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务组执行ID',
  `LOG_INFO` longtext CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '日志详细信息',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务执行日志' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_grp
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_grp`;
CREATE TABLE `sys_batch_grp`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务组ID',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `BATCH_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务组名称',
  `DETAIL` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '批处理任务组详情',
  `PRE_CONDITION` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '批处理组前置条件',
  `PRE_BATCH_GROUP` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '父批处理组',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务组' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_grp_prdlink
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_grp_prdlink`;
CREATE TABLE `sys_batch_grp_prdlink`  (
  `GROUP_SEQ` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理产品组ID',
  `PRODUCT_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '产品代码',
  `PRODUCT_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '产品名称',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`GROUP_SEQ`, `PRODUCT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理产品组产品关联' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_grp_pre_con
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_grp_pre_con`;
CREATE TABLE `sys_batch_grp_pre_con`  (
  `CONDITION_KEY` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理组前置条件ID',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `CONDITION_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '条件名称',
  `VALUE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '条件完成结果（0: false, 1: true）',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`CONDITION_KEY`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理组前置条件' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_grp_pri
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_grp_pri`;
CREATE TABLE `sys_batch_grp_pri`  (
  `DETAIL_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务组执行ID',
  `GROUP_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组实例ID',
  `EXECUTE_DATE` datetime NOT NULL COMMENT '最大维度的日期（页面选择的账套日或自动批时的账套日）',
  `PRI` int NULL DEFAULT NULL COMMENT '优先级',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`DETAIL_SEQ_NO`, `GROUP_SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '任务组实例' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_hand_task
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_hand_task`;
CREATE TABLE `sys_batch_hand_task`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL,
  `TASK_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务组执行ID',
  `BATCH_NAME` text CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务名称',
  `STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理执行状态（UNR：未执行,RUN：执行中,END：正常结束，EXP：异常结束）',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `ERRMSG` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '错误信息',
  `UPDATE_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '修改人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '修改时间',
  `ERRCODE` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '错误编码',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = 'ctrlm跑批手工调度' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_ind_exec_info
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_ind_exec_info`;
CREATE TABLE `sys_batch_ind_exec_info`  (
  `IND_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标编号',
  `BATCH_EXEDETAIL_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务组执行ID',
  `EXECUTE_DATE` datetime NOT NULL COMMENT '批处理执行日',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`IND_ID`, `BATCH_EXEDETAIL_SEQ_NO`, `EXECUTE_DATE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务执行指标信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_job
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_job`;
CREATE TABLE `sys_batch_job`  (
  `BATCH_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务组',
  `TASK_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`BATCH_SEQ_NO`, `TASK_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务组任务关联' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_job_inst
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_job_inst`;
CREATE TABLE `sys_batch_job_inst`  (
  `BATCH_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组实例ID',
  `TASK_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '维度名',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`BATCH_SEQ_NO`, `TASK_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务组实例与任务关联' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_model
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_model`;
CREATE TABLE `sys_batch_model`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序列号',
  `MODEL_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '模型名称',
  `MODEL_STRING` longtext CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '模型节点字符串',
  `CREATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理启动模型' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_node_info
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_node_info`;
CREATE TABLE `sys_batch_node_info`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序列号',
  `MODEL_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型序列号',
  `TASK_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务id',
  `CREATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理模型节点信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_node_rel
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_node_rel`;
CREATE TABLE `sys_batch_node_rel`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序列号',
  `MODEL_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '模型序列号',
  `SRC_NODE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '源节点ID',
  `DST_NODE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '目标节点ID',
  `CREATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理模型节点关系信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_prd_grp
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_prd_grp`;
CREATE TABLE `sys_batch_prd_grp`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理产品组ID',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `GROUP_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理产品组名称',
  `DETAIL` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '批处理产品组详情',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理产品组' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_quartz_config
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_quartz_config`;
CREATE TABLE `sys_batch_quartz_config`  (
  `CONFIG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '配置编号',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `PRD_GRP_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '产品组代码',
  `TASK_GRP_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务组代码',
  `QUARTS_CONFIG` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '定时配置',
  `QUARTS_CONFIG_DESC` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '定时配置说明',
  `REMARK` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '备注',
  `OPERATE_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '操作类型',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `EXECUTE_DATE_TYPE` int NULL DEFAULT NULL COMMENT '批处理开始日 0:当前系统日期 -1:当前系统日期的前一日',
  PRIMARY KEY (`CONFIG_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '系统定时任务配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_runtime
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_runtime`;
CREATE TABLE `sys_batch_runtime`  (
  `SERVER_NAME` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '服务器名称',
  `BATCH_DETAIL_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理detail的序号',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '系统代码',
  `DI_1` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '第一维度值',
  `DI_2` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '第二维度值',
  `DI_3` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '第三维度值',
  `DI_4` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '第四维度值',
  `DI_5` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '第五维度值',
  `TASK_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务id',
  PRIMARY KEY (`SERVER_NAME`, `BATCH_DETAIL_SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理进行时' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_server_info
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_server_info`;
CREATE TABLE `sys_batch_server_info`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '序列号',
  `PROGRAM_ID` bigint NULL DEFAULT NULL COMMENT 'PID',
  `SERVER_NAME` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理服务器名称',
  `SERVER_ADDRESS` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理服务器地址',
  `PORT` bigint NOT NULL COMMENT '批处理管理服务监听端口号',
  `STATUS` varchar(10) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理服务器状态',
  `SSH_PORT` bigint NOT NULL DEFAULT 22 COMMENT 'SSH端口号',
  `SSH_USER` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT 'SSH用户名',
  `SSH_PASSWORD` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT 'SSH用户密码（支持ENC加密）',
  `COMMAND` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '批处理控制脚本（可以是文件或者命令）',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '批处理服务器第一次启动时间',
  `STOP_TIME` datetime NULL DEFAULT NULL COMMENT '批处理服务器停止时间',
  `RESTART_TIME` datetime NULL DEFAULT NULL COMMENT '批处理服务器重启时间',
  `VERSION` bigint NOT NULL DEFAULT 1 COMMENT '版本号',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理服务器信息配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_task
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_task`;
CREATE TABLE `sys_batch_task`  (
  `TASK_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务代码',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `TASK_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务名称',
  `FTASK_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '父任务代码',
  `BEAN_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '批处理业务名称',
  `TASK_PRI` int NULL DEFAULT NULL COMMENT '任务优先级',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `IS_BATCH_START_TARGET` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否批处理启动执行对象',
  PRIMARY KEY (`TASK_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_unistart
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_unistart`;
CREATE TABLE `sys_batch_unistart`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '流水号',
  `TASK_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务名称',
  `PRD_GROUP_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '账套组',
  `BUSI_START_DATE` datetime NULL DEFAULT NULL COMMENT '业务开始日期',
  `BUSI_END_DATE` datetime NULL DEFAULT NULL COMMENT '业务结束日期',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `END_TIME` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '执行状态（UNR：未执行,RUN：执行中,END：正常结束，EXP：异常结束）',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理统一启动信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_unistart_detail
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_unistart_detail`;
CREATE TABLE `sys_batch_unistart_detail`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '流水号',
  `DETAIL_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '明细流水号，对应任务组执行信息流水号',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '系统编码',
  `PRD_GROUP_SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '账套组',
  `BATCHGRP_SEQ_NO` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '任务组',
  `ORDER_NO` bigint NOT NULL COMMENT '顺序',
  `BUSI_DATE` datetime NULL DEFAULT NULL COMMENT '业务日期',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `END_TIME` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '执行状态（UNR：未执行,RUN：执行中,END：正常结束，EXP：异常结束）',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`, `DETAIL_SEQ_NO`, `ORDER_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理统一启动明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batch_unistart_grpconfig
-- ----------------------------
DROP TABLE IF EXISTS `sys_batch_unistart_grpconfig`;
CREATE TABLE `sys_batch_unistart_grpconfig`  (
  `CONFIG_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '配置号',
  `ORDER_NO` bigint NOT NULL COMMENT '顺序',
  `BATCHGRP_SEQ_NO` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组',
  `GRP_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '任务组类型(T日,T+1日,日切等)',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`CONFIG_ID`, `ORDER_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理统一启动任务组配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_batchgrp_exec_info
-- ----------------------------
DROP TABLE IF EXISTS `sys_batchgrp_exec_info`;
CREATE TABLE `sys_batchgrp_exec_info`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务组执行ID',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `BATCH_SEQ_NO` text CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理任务所属任务组',
  `PRD_GROUP_SEQ_NO` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '产品组',
  `START_DATE` datetime NOT NULL COMMENT '批处理任务启动开始日期',
  `END_DATE` datetime NOT NULL COMMENT '批处理任务启动截止日期',
  `DETAIL_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '批处理任务组执行名称',
  `OTHER_PARAM1` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数1',
  `OTHER_PARAM2` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数2',
  `OTHER_PARAM3` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数3',
  `OTHER_PARAM4` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数4',
  `OTHER_PARAM5` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '其他参数5',
  `STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '批处理执行状态（UNR：未执行,RUN：执行中,END：正常结束，EXP：异常结束）',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '批处理任务组执行信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_captcha_code
-- ----------------------------
DROP TABLE IF EXISTS `sys_captcha_code`;
CREATE TABLE `sys_captcha_code`  (
  `id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `captcha_value` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'code值',
  `expiration_time` timestamp NOT NULL COMMENT '过期时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_datadict
-- ----------------------------
DROP TABLE IF EXISTS `sys_datadict`;
CREATE TABLE `sys_datadict`  (
  `DICT_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '字典代码',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `DICT_CNNAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '字典中文名称',
  `DICT_ENNAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '字典英文名称',
  `UPDATE_FLG` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '用户可更改标识',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`DICT_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据字典' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_datadict_list
-- ----------------------------
DROP TABLE IF EXISTS `sys_datadict_list`;
CREATE TABLE `sys_datadict_list`  (
  `DICT_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '字典代码',
  `ITEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '数据代码',
  `ITEM_VALUE` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数值',
  `ORDER_NO` int NOT NULL COMMENT '排列顺序',
  `DEFAULT_VALUE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '默认值',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`DICT_CODE`, `ITEM_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据字典明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_datadict_list_link
-- ----------------------------
DROP TABLE IF EXISTS `sys_datadict_list_link`;
CREATE TABLE `sys_datadict_list_link`  (
  `DICT_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '字典代码',
  `ITEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '数据代码',
  `LINKED_DICT_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '关联字典代码',
  `LINKED_ITEM_CODE` char(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '关联数据代码',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`DICT_CODE`, `ITEM_CODE`, `LINKED_DICT_CODE`, `LINKED_ITEM_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据字典明细关联' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_date
-- ----------------------------
DROP TABLE IF EXISTS `sys_date`;
CREATE TABLE `sys_date`  (
  `CUR_DATE` datetime NOT NULL COMMENT '当前系统时间',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码（默认是ALL）',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`CUR_DATE`, `SYSTEM_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '当前系统时间' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_field_mapper
-- ----------------------------
DROP TABLE IF EXISTS `sys_field_mapper`;
CREATE TABLE `sys_field_mapper`  (
  `TABLE_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '表名称代码',
  `TABLE_CODE_ALIAS` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '表别名，利于查询区分',
  `FIELD_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '表字段代码',
  `FIELD_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '表字段名称',
  `RULE_TYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '01' COMMENT '规则类型，01：数据字典，02：关联url，03：文本',
  `TEXT_TYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文本类型时的类型，01：字符串，02：数值, 03:日期',
  `TEXT_TYPE_LENGTH` int NULL DEFAULT NULL COMMENT '文本类型时的长度',
  `VALUE_MAPPER` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关联值：数据字典代码或URL',
  `URL_METHOD` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'GET' COMMENT 'URL请求的方式：GET, POST',
  `CALC_METHOD` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '比较方法:数据字典SUP_OPERATOR的ITEMCODE',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`TABLE_CODE`, `RULE_TYPE`, `FIELD_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '表字段取值逻辑关系' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_help_topic
-- ----------------------------
DROP TABLE IF EXISTS `sys_help_topic`;
CREATE TABLE `sys_help_topic`  (
  `help_topic_id` int UNSIGNED NOT NULL,
  `name` char(64) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL,
  `help_category_id` smallint UNSIGNED NOT NULL,
  `description` text CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL,
  `example` text CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL,
  `url` text CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL,
  `ID` int UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_organ
-- ----------------------------
DROP TABLE IF EXISTS `sys_organ`;
CREATE TABLE `sys_organ`  (
  `ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构号',
  `ORGTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '机构类型 M 省联社，C 成员社，P 辖区 ，O其他',
  `CTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '机构性质[CTYPE , C 　?D市]',
  `BRATTR` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '网点性质[字典分类 WSATTR ]',
  `SUPTOTORG` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ORGNAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构名称',
  `ADDRESS` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构地址',
  `CITY` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TEL` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '电话',
  `IPADDR` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `ZIP` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '邮政编码',
  `CONTACT` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PTYFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构部门区分 D - 代表部门 不填代表 机构',
  `CREATEDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `CREATEUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人员',
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1 - 用来作为存储树结构使用',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2 在资金3.0系统此处用来代表启用禁用情况',
  `FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `FIELD4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段4',
  `FIELD5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段5',
  `CSTPORGNO` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PAYBANKCODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '大额支付行号',
  `FINLICENCE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '金融许可证',
  `CREDITCODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '统一社会信用代码',
  `AGENRATING` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构评级',
  `AREA` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属地区',
  PRIMARY KEY (`ORGID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '机构信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_organ_ext
-- ----------------------------
DROP TABLE IF EXISTS `sys_organ_ext`;
CREATE TABLE `sys_organ_ext`  (
  `ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构号',
  `KA_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '核算机构号',
  `INNER_ORG` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属内部机构',
  `TM_CREATETIME` timestamp NULL DEFAULT NULL COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人员',
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL COMMENT '更新时间',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ORGID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_page_card
-- ----------------------------
DROP TABLE IF EXISTS `sys_page_card`;
CREATE TABLE `sys_page_card`  (
  `CARD_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '卡片ID',
  `CARD_NAME` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '卡片名称',
  `CARD_TITLE` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '卡片展示title',
  `URL` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '卡片数据获取路径',
  `INDEX_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'index' COMMENT '卡片所属',
  `POSITION` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '位置',
  `CARD_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'table' COMMENT '卡片类型:table,echart',
  `CARD_SETTING` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '表格列属性或图表的chartsetting等配置数据',
  `CARD_DATA` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '卡片数据',
  `CREATE_USER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`CARD_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '页面卡片信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_para
-- ----------------------------
DROP TABLE IF EXISTS `sys_para`;
CREATE TABLE `sys_para`  (
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL DEFAULT 'ALL' COMMENT '系统代码',
  `PARA_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数代码',
  `PARAM_VALUE` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '参数值',
  `DATA_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '数据类型(01:文字列,02:下拉框,03:日期)',
  `DATA_SCOPE` varchar(100) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '选择范围',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`SYSTEM_CODE`, `PARA_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '系统参数' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_param_config
-- ----------------------------
DROP TABLE IF EXISTS `sys_param_config`;
CREATE TABLE `sys_param_config`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `PARAM_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `BUSINESS_CLASS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `BUSITYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUBBUSITYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARAM_KEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARAM_VALUE` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数值',
  `PARAM_NAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DATA_TYPE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARAM_CLSNO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CONTROL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUB_PARAM_KEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUB_PARAM_VALUE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUB_PARAM_NAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUB_DATA_TYPE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUB_PARAM_CLSNO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUB_CONTROL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_CREATETIME` timestamp NULL DEFAULT NULL,
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `REMARK` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL,
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_ORGID` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_EFFECTFLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD2` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_param_module
-- ----------------------------
DROP TABLE IF EXISTS `sys_param_module`;
CREATE TABLE `sys_param_module`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '32位UUID',
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '菜单ID',
  `PARAM_KEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数key',
  `TM_CREATETIME` timestamp NOT NULL COMMENT '创建时间',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL COMMENT '修改日期',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `MODULENAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '参数配置关联菜单表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_script_log
-- ----------------------------
DROP TABLE IF EXISTS `sys_script_log`;
CREATE TABLE `sys_script_log`  (
  `LOG_ID` int NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `SCRIPT_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '脚本、包+函数、存储过程等的名称\n            包名.文件名/类名.函数名',
  `ANCESTORS_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '祖宗们的名字（太爷爷、爷爷、爸爸调用层级关系）',
  `PAGE_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '画面代码',
  `ELEMENT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '要素代码',
  `SCRIPT_PARAMS` varchar(4000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '参数，写成json格式',
  `START_TIME` datetime NULL DEFAULT NULL COMMENT '脚本（函数、过程）执行开始时间',
  `LOG_INFO` varchar(4000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '日志信息',
  `LOG_DETAIL_INFO` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '日志明细信息（如具体的SQL代码段，查询结果数据）',
  `INFO_TYPE` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '日志类型：0:debug 1:info 2:warning 3:error',
  `SCRIPT_LINE` smallint NULL DEFAULT NULL COMMENT '写入日志语句在SQL脚本中的代码行数',
  `SQL_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据库错误代码',
  `SQL_ERR` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据库错误消息\n            ',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `CREATE_TIME` datetime NOT NULL,
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `UPDATE_TIME` datetime NOT NULL,
  PRIMARY KEY (`LOG_ID`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 14836 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '脚本日志表（python、sql存储过程、函数等脚本记录的日志）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_server_pri
-- ----------------------------
DROP TABLE IF EXISTS `sys_server_pri`;
CREATE TABLE `sys_server_pri`  (
  `SERVER_NAME` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '服务器名称',
  `SYSTEM_CODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PRI` bigint NOT NULL COMMENT '优先级',
  `MONITOR_SERVER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '监控的服务器',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '最新更新时间',
  PRIMARY KEY (`SERVER_NAME`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '服务器优先级' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_sort_test
-- ----------------------------
DROP TABLE IF EXISTS `sys_sort_test`;
CREATE TABLE `sys_sort_test`  (
  `SORT_ORDER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '排序编号',
  `IND_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标名称',
  PRIMARY KEY (`SORT_ORDER`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '排序顺序' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_table_sort
-- ----------------------------
DROP TABLE IF EXISTS `sys_table_sort`;
CREATE TABLE `sys_table_sort`  (
  `user_id` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '用户ID',
  `table_id` varchar(256) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '表单ID',
  `columns` text CHARACTER SET utf8 COLLATE utf8_bin NULL,
  PRIMARY KEY (`user_id`, `table_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '系统表格排序列' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_users
-- ----------------------------
DROP TABLE IF EXISTS `sys_users`;
CREATE TABLE `sys_users`  (
  `USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '柜员代码',
  `ORGID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构代码',
  `USERNAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '柜员姓名',
  `USERCLASS` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '柜员类别 [字典分类 TMCLS ]',
  `USERLVL` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '柜员级别',
  `SEX` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '性别 [0 女，1男]',
  `IDCARD` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '身份证号',
  `PASSWORD` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用户密码',
  `STATUS` int NULL DEFAULT 1 COMMENT '启用状　?[1 启用　?禁用]',
  `ADMINFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '管理员标识[S - 超级管理员 Y 是，N不是]',
  `TELNO` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '联系电话',
  `CREATEDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建日期',
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT 'D 删除 A 新建 E 有效',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '预留字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '预留字段2',
  `FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '预留字段3',
  `pwchangedate` timestamp NULL DEFAULT NULL COMMENT '密码预更新时间',
  `ERRORTIMES` int NULL DEFAULT NULL COMMENT '连续错误登陆次数',
  `LASTERRORTIME` timestamp NULL DEFAULT NULL COMMENT '上次登录错误时间',
  `firstTime` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否初次登录',
  `changePwdDate` date NULL DEFAULT NULL COMMENT '上次修改密码时间',
  PRIMARY KEY (`USERID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_users_ext
-- ----------------------------
DROP TABLE IF EXISTS `sys_users_ext`;
CREATE TABLE `sys_users_ext`  (
  `id` int NOT NULL AUTO_INCREMENT,
  `userid` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `menu_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `default_template` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `field1` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `field2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `field3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `create_user` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_user` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL COMMENT '更新时间',
  `oldpwd` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 77 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_users_pwd_his
-- ----------------------------
DROP TABLE IF EXISTS `sys_users_pwd_his`;
CREATE TABLE `sys_users_pwd_his`  (
  `USERID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户id',
  `PWD` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用户密码',
  `TIMES` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '第n次修改',
  PRIMARY KEY (`USERID`, `TIMES`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户历史密码表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for t_news_text_fcdb
-- ----------------------------
DROP TABLE IF EXISTS `t_news_text_fcdb`;
CREATE TABLE `t_news_text_fcdb`  (
  `NEWS_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '新闻编号',
  `NEWS_DATE` datetime NULL DEFAULT NULL COMMENT '发布日期',
  `NEWS_TITLE` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '新闻标题',
  `NEWS_CONTENT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '新闻内容',
  `URL` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '网络链接地址',
  `CONTENT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指标类型',
  `CUSTOMER_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '机构编码',
  `REMARK` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `INPUT_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入方法',
  `INPUT_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '导入用户',
  PRIMARY KEY (`NEWS_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '新闻主表（新版负面）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for test_shigq
-- ----------------------------
DROP TABLE IF EXISTS `test_shigq`;
CREATE TABLE `test_shigq`  (
  `id` bigint NOT NULL,
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `age` tinyint NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_analysis_model
-- ----------------------------
DROP TABLE IF EXISTS `tm_analysis_model`;
CREATE TABLE `tm_analysis_model`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `DIMENSIONS_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `MODEL_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `MODEL_NAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `T_DESCRIBE` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SCRIPT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `SCRIPT_COLUMN` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `CONFIG` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `TM_CREATETIME` timestamp NULL DEFAULT NULL,
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_UPDATETIME` datetime NULL DEFAULT NULL,
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_EFFECTFLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_approve_rule
-- ----------------------------
DROP TABLE IF EXISTS `tm_approve_rule`;
CREATE TABLE `tm_approve_rule`  (
  `RULE_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则ID',
  `BUSINESS_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务品种 BUSINESSCATE 字典',
  `RULE_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则名称',
  `RULE_DESC` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则描述',
  `RULE_TEXT` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '规则内容',
  `FORBID_FLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'N' COMMENT '禁止预警标志 字典YN',
  `TM_EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2 ',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`RULE_ID`) USING BTREE,
  INDEX `IDX_APPROVAE_BUSINESSTYPE`(`BUSINESS_TYPE` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '交易预审批匹配规则设置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_approve_rule_checked
-- ----------------------------
DROP TABLE IF EXISTS `tm_approve_rule_checked`;
CREATE TABLE `tm_approve_rule_checked`  (
  `BUSINESS_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务品种',
  `RULE_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则ID',
  `TM_EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2 ',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`BUSINESS_TYPE`, `RULE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '已选择的交易预审批匹配规则' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_bat_reg
-- ----------------------------
DROP TABLE IF EXISTS `tm_bat_reg`;
CREATE TABLE `tm_bat_reg`  (
  `BAT_ID` bigint NOT NULL,
  `BAT_NAME` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `BAT_DESC` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `BAT_PERIOD` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `BAT_TIME` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `BAT_EXPR` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_CREATETIME` timestamp NOT NULL,
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TM_ORGID` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL,
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_EFFECTFLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TM_FIELD1` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD2` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD3` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`BAT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '批任务注册表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_businesskey_generate_rule
-- ----------------------------
DROP TABLE IF EXISTS `tm_businesskey_generate_rule`;
CREATE TABLE `tm_businesskey_generate_rule`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据主键',
  `BUSINESSTYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型',
  `SEQ_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '序号编号',
  `SEQ_MODULE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '序号所属模块',
  `MAX_VALUE` bigint NULL DEFAULT NULL COMMENT '最大值',
  `MIN_VALUE` bigint NULL DEFAULT NULL COMMENT '最小值',
  `GENERATE_RULE` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '序号生成规则',
  `TM_CREATETIME` timestamp(6) NOT NULL COMMENT '创建时间',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人员',
  `TM_UPDATETIME` timestamp(6) NULL DEFAULT NULL COMMENT '更新时间',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `TM_EFFECTFLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据有效标识  D 无效 E 有效',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '公共_业务编号生成规则配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_campisi_mapping
-- ----------------------------
DROP TABLE IF EXISTS `tm_campisi_mapping`;
CREATE TABLE `tm_campisi_mapping`  (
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

-- ----------------------------
-- Table structure for tm_card
-- ----------------------------
DROP TABLE IF EXISTS `tm_card`;
CREATE TABLE `tm_card`  (
  `id` int NOT NULL AUTO_INCREMENT,
  `card_id` int NOT NULL,
  `parent_id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_eng_name` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_cn_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `class_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `card_param` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_data` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `card_height` int NULL DEFAULT NULL,
  `card_width` int NULL DEFAULT NULL,
  `card_count` int NULL DEFAULT NULL,
  `card_api` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_from` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `column1` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `column2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `column3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `column4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `column5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 102 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_card_grp
-- ----------------------------
DROP TABLE IF EXISTS `tm_card_grp`;
CREATE TABLE `tm_card_grp`  (
  `GRD_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '卡片组代码',
  `GRP_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '卡片组名称',
  `FJJD_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '父级节点名称',
  `FJJD_ID` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '父级节点id',
  `EFFC_FLG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT 'E - 启用 D - 禁用',
  `CREATE_USER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `CREATE_TIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `UPDATE_USER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `UPDATE_TIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `GRD_TYPE` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'COCKPIT' COMMENT '卡组类型：COCKPIT-驾驶舱, PEER_COMPARE-同业对比',
  PRIMARY KEY (`GRD_ID`) USING BTREE,
  UNIQUE INDEX `uk_grd_id_type`(`GRD_ID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '卡片组管理' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_chart_group
-- ----------------------------
DROP TABLE IF EXISTS `tm_chart_group`;
CREATE TABLE `tm_chart_group`  (
  `ID` char(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模块页编号',
  `GROUP_NAME` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模块页名称',
  `GROUP_DESC` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模块页描述',
  `IS_DESKTOP` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '是否工作台 FALSE - TRUE',
  `TM_CREATETIME` timestamp NOT NULL COMMENT '创建时间',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '所属机构ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_EFFECTFLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '有效标识 \'E\' - 有效 \'D\' - 失效',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `TM_FLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '启用标志',
  `SYS_ID` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'SYS_CODE-SYS_ORIGIN (系统编号和系统接入方式拼接)',
  `DATA_TYPE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据类型: 0模块页 1工作台面板',
  `IS_COLLECT` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否收藏: Y是 N否',
  `IS_SHARE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否共享: Y是 N否',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '模块页权限信息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_chart_panel_collect
-- ----------------------------
DROP TABLE IF EXISTS `tm_chart_panel_collect`;
CREATE TABLE `tm_chart_panel_collect`  (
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

-- ----------------------------
-- Table structure for tm_combination
-- ----------------------------
DROP TABLE IF EXISTS `tm_combination`;
CREATE TABLE `tm_combination`  (
  `COMBID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DESCB` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TABTYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_CREATETIME` timestamp NULL DEFAULT NULL,
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL,
  `TM_EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD2` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD3` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`COMBID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_combination_detail
-- ----------------------------
DROP TABLE IF EXISTS `tm_combination_detail`;
CREATE TABLE `tm_combination_detail`  (
  `COMBID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '组合ID',
  `TABNAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'tab页名称',
  `OPENTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'tab页类型',
  `ORDNO` int NOT NULL COMMENT 'tab页排序',
  `COMBINURL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'tab页地址',
  `WORKFLOWFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否有流程',
  `GROUPID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关联页地址',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD2` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD3` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`COMBID`, `ORDNO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '组合管理 明细' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_columns
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_columns`;
CREATE TABLE `tm_custom_columns`  (
  `ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `NAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名称',
  `BIZ_TYPE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型 - 来自数据字典',
  `BIZ_TYPE_CODE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型编码',
  `DESCRIBE` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '描述',
  `TEMPLATE_API` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模板接口',
  `FORBID_API` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '启/禁用接口',
  `DELETE_API` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '删除接口',
  `UPLOAD_API` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '上传接口',
  `HAS_INDEX` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '显示序号列',
  `HAS_ACTION` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '显示操作列',
  `SCRIPT` varchar(4096) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '脚本配置',
  `SCRIPT_COLUMN` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '本列',
  `TM_CREATETIME` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_EFFECTFLAG` char(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `TM_FIELD1` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD2` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `DEFINFO_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '自定义列表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_columns_field
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_columns_field`;
CREATE TABLE `tm_custom_columns_field`  (
  `ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `PARENT_ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '自定义列ID',
  `COLUMNS_CODE` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段CODE',
  `COLUMNS_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段名称',
  `SCRIPT_COLUMN` varchar(4000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段配置',
  `TM_FIELD1` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ID`, `PARENT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '自定义列字段配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_columns_relation
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_columns_relation`;
CREATE TABLE `tm_custom_columns_relation`  (
  `id` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `parent_id` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `link_type` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `link_content` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `link_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `parameter` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `status` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '0',
  `tm_field1` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `tm_field2` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `tm_field3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_columns_user
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_columns_user`;
CREATE TABLE `tm_custom_columns_user`  (
  `ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `CUSTOM_ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '自定义列ID',
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '菜单ID',
  `USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户ID',
  `SCRIPT_COLUMN` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '列配置脚本',
  `CLIENT_TYPE` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PC' COMMENT '客户端类型',
  `TIMESTAMP` bigint NOT NULL COMMENT '时间戳',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '自定义列用户配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_field
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_field`;
CREATE TABLE `tm_custom_field`  (
  `FIELD_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段代码',
  `FIELD_LABEL` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段标签',
  `FIELD_TYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段类型',
  `FIELD_ATTRIBUTE` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段属性',
  `FIELD_DESCRIBE` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段描述',
  `TM_FLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '启停标识',
  `TM_CREATETIME` timestamp NULL DEFAULT NULL COMMENT '创建时间',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构',
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL COMMENT '修改时间',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_EFFECTFLAG` char(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '有效标志',
  `TM_FIELD1` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_field_data
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_field_data`;
CREATE TABLE `tm_custom_field_data`  (
  `ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FORM_ID` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '表单ID',
  `OBJECT_ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务主键',
  `FIELD_CODE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '字段代码',
  `FIELD_DATA` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段数据',
  `TM_CREATETIME` timestamp NOT NULL COMMENT '创建时间',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构',
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL COMMENT '修改时间',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_EFFECTFLAG` char(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '有效标志',
  `TM_FIELD1` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '自定义字段数据' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_field_group
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_field_group`;
CREATE TABLE `tm_custom_field_group`  (
  `ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FIELD_GROUP_NAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '字段组名称',
  `FIELD_GROUP_DESCRIBE` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段组描述',
  `FIELD_GROUP_INCLUDE` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '关联字段',
  `BIZ_TYPE_CODE` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务类型编号',
  `TM_CREATETIME` timestamp NOT NULL COMMENT '创建时间',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '所属机构',
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL COMMENT '修改时间',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_EFFECTFLAG` char(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '有效标志',
  `TM_FIELD1` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '字段组' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_field_group_relation
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_field_group_relation`;
CREATE TABLE `tm_custom_field_group_relation`  (
  `ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `FORM_ID` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '表单ID',
  `FIELD_GROUP_ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '字段组ID',
  `TM_FIELD1` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '组与实例的关系表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_script
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_script`;
CREATE TABLE `tm_custom_script`  (
  `ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `PID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '父ID',
  `SYSID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '系统ID',
  `SCRIPT_NAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名称',
  `SCRIPT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '类型  0: 目录   1:  脚本',
  `TM_CREATETIME` timestamp NOT NULL COMMENT '创建时间',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL COMMENT '修改日期',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_EFFECTFLAG` char(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '有效标识',
  `TM_FIELD1` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '上线导出脚本' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_script_child
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_script_child`;
CREATE TABLE `tm_custom_script_child`  (
  `ID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `PID` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '上线导出脚本ID',
  `INSERT_SCRIPT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'insert SQL语句',
  `SELECT_SCRIPT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'select SQL语句',
  `DELETE_SCRIPT` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'delete SQL语句',
  `TM_FIELD1` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '上线导出脚本的子表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_custom_template
-- ----------------------------
DROP TABLE IF EXISTS `tm_custom_template`;
CREATE TABLE `tm_custom_template`  (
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

-- ----------------------------
-- Table structure for tm_data_definfo
-- ----------------------------
DROP TABLE IF EXISTS `tm_data_definfo`;
CREATE TABLE `tm_data_definfo`  (
  `DEFINFO_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '定义ID',
  `DATA_CLAZZ_NAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据权限类名',
  `DATA_METHOD_NAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据权限方法名',
  `DATA_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据权限名称',
  `DATA_DESC` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据权限描述',
  `DATA_BUSINESSNO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务类型',
  `DATA_REVALUE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据权限返回值类型  如果是列或者行的返回值类型 必须填写',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `TM_FEILD4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段4',
  `TM_FEILD5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段5',
  PRIMARY KEY (`DEFINFO_ID`) USING BTREE,
  UNIQUE INDEX `IDX_DATA_PERMIT_CLZZ_METHOD`(`DATA_CLAZZ_NAME` ASC, `DATA_METHOD_NAME` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '数据权限业务范围定义表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_data_element
-- ----------------------------
DROP TABLE IF EXISTS `tm_data_element`;
CREATE TABLE `tm_data_element`  (
  `ELEMENT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '元素ID',
  `DEFINFO_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据权限定义表ID',
  `ELEMENT_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '元素编码',
  `ELEMENT_NAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素名称',
  `ELEMENT_DESC` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素描述',
  `ELEMENT_SCALE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'A' COMMENT '要素范围 A - 公共 C - 列要素 R - 行要素',
  `ELEMENT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素类型  机构、用户、系统、字符串、日期、日期字符串类型、数字类型、字典',
  `ELEMENT_JAVA_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素字段类型 string int List 列表',
  `ELEMENT_VALUE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素相关值',
  `ORDE` int NULL DEFAULT 1 COMMENT '模块排序序号',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ELEMENT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_data_plan
-- ----------------------------
DROP TABLE IF EXISTS `tm_data_plan`;
CREATE TABLE `tm_data_plan`  (
  `PLAN_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '方案ID',
  `DEFINFO_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据权限定义表ID',
  `PLAN_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '方案名称',
  `PLAN_DESC` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '方案描述',
  `PLAN_DEFAULT` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'N' COMMENT '是否默认方案 YN',
  `TM_FLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '启用 禁用表示 E - 启用 D - 禁用',
  `TM_EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '有效标志',
  `ROW_FILTER_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '过滤类型 SQL过滤 或者 RE返回值过滤',
  `APPEND_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'SQ过滤 需要指定SQL是 APPENDOR APPENDAND 视图模式',
  `EXPR` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据行权限表达式',
  `ORDE` int NULL DEFAULT 1 COMMENT '模块排序序号',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人ID',
  `TM_ORGID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`PLAN_ID`) USING BTREE,
  INDEX `IDX_DEFINFO_ID`(`DEFINFO_ID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '数据权限方案表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_data_plan_allot
-- ----------------------------
DROP TABLE IF EXISTS `tm_data_plan_allot`;
CREATE TABLE `tm_data_plan_allot`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `PLAN_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '方案ID',
  `ALLOT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分配类型 机构 角色 用户',
  `ALLOT_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分配编号 根据分配类型区分',
  PRIMARY KEY (`ID`) USING BTREE,
  INDEX `IDX_ALLOTCODE_TYPE`(`PLAN_ID` ASC, `ALLOT_TYPE` ASC, `ALLOT_CODE` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '数据权限方案分配' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_formdata_validation
-- ----------------------------
DROP TABLE IF EXISTS `tm_formdata_validation`;
CREATE TABLE `tm_formdata_validation`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '序号',
  `SCRIPTNAME` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '脚本名称',
  `SCRIPTTEXT` varchar(8000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '脚本内容',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_EFFECTFLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '有效标识 \'E\' - 有效 \'D\' - 失效',
  `TM_FIELD1` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `IS_INHERIT` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否继承',
  `NODE_TYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点类型',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '表单数据验证表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_formdata_validation_detail
-- ----------------------------
DROP TABLE IF EXISTS `tm_formdata_validation_detail`;
CREATE TABLE `tm_formdata_validation_detail`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '序号',
  `PID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主表序号',
  `REQURL` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '请求接口',
  `FLOWKEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '流程key',
  `FLOWTASKSEQ` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '流程节点',
  `TM_ORGID` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构ID',
  `TM_FIELD1` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '表单数据验证明细表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_module
-- ----------------------------
DROP TABLE IF EXISTS `tm_module`;
CREATE TABLE `tm_module`  (
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '菜单编号',
  `MODULENAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '功能点名称',
  `FUMODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '父级功能',
  `GROUPID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模块组ID/模块页id',
  `SYSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '系统ID',
  `MODULETYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'module' COMMENT '菜单类型 directory - 目录 module - 菜单 btn - 按钮',
  `ORDE` int NULL DEFAULT 1 COMMENT '模块排序序号',
  `BUSINESSTYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务品种 (字典分类BUSINESSTYPE)',
  `WORKFLOWFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '是否流程 YN',
  `WORKBENCHFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'N' COMMENT '是否工作台 YN',
  `ICON` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '图标',
  `PERMITTAG` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '权限标识 和代码中的RequiresPermissions 对应',
  `PERMITFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'B' COMMENT '页面属性 A - 管理 B - 业务(管理员无权限)  C - 公用',
  `SHOWFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'Y' COMMENT '显示/隐藏 字典YN',
  `OUTURL` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否外链 Y - 是 N 否',
  `URLPATH` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模块跳转的连接',
  `ROUTERURL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '路由地址',
  `COMPONENTURL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '组件地址',
  `OPENTYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '关联类型 OPENTYPE 字典',
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后更新时间',
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最后更新人',
  `TM_FLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '启用禁用 E D ',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '数据有效标识  D 删除 A 新建 E 有效',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1 用来设置显示和隐藏 0 - 隐藏 1 或者其他都是显示',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `FIELD4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段4',
  `FIELD5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段5',
  PRIMARY KEY (`MODULEID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '菜单表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_module_btn
-- ----------------------------
DROP TABLE IF EXISTS `tm_module_btn`;
CREATE TABLE `tm_module_btn`  (
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '菜单编号',
  `BTNKEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '按钮关键字 save add 等 也可支持自定义(当前菜单才有的权限)',
  `BTNNM` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '按钮名称',
  `MODULETYPE` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'btn' COMMENT '模块类型 directory - 目录 module - 菜单 btn - 按钮',
  `ICON` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '图标',
  `ORDE` int NULL DEFAULT 1 COMMENT '模块排序序号',
  `PERMITTAG` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '权限标识 和代码中的RequiresPermissions 对应',
  `PERMITFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'C' COMMENT '按钮属性 A - 管理  B - 业务(管理员无权限进入)  C - 公用',
  `SHOWFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'Y' COMMENT '是否显示/隐藏 YN 默认 Y',
  `TM_FLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '启用禁用 E D ',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '数据有效标识  D 删除 A 新建 E 有效',
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后更新时间',
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最后更新人',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `FIELD4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段4',
  `FIELD5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段5',
  `COMPONENTURL` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `BTN_POSITION` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PARAMETER` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  PRIMARY KEY (`MODULEID`, `BTNKEY`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '菜单按钮表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_module_collection
-- ----------------------------
DROP TABLE IF EXISTS `tm_module_collection`;
CREATE TABLE `tm_module_collection`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `MODULE_ORDER` int NULL DEFAULT NULL,
  `MODULENAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUBJECT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SUBJECT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SYSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_CREATETIME` timestamp NULL DEFAULT NULL,
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_ORGID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL,
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD1` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD2` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD3` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FUMODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_module_recentuse
-- ----------------------------
DROP TABLE IF EXISTS `tm_module_recentuse`;
CREATE TABLE `tm_module_recentuse`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `MODULENAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SYSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ORDENUM` int NULL DEFAULT NULL,
  `FREQUENCY` int NULL DEFAULT NULL,
  `TM_CREATETIME` timestamp NULL DEFAULT NULL,
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_ORGID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL,
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD1` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD2` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD3` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_role_btn_permit
-- ----------------------------
DROP TABLE IF EXISTS `tm_role_btn_permit`;
CREATE TABLE `tm_role_btn_permit`  (
  `ROLEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色id',
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '菜单id',
  `BTNKEY` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '按钮key信息 add - 新增 save - 保存 等等 支持自定义',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ROLEID`, `MODULEID`, `BTNKEY`) USING BTREE,
  INDEX `IDX_ROLE_PERMIT_ROLEID2`(`ROLEID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色 模块 按钮 资源权限' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_role_module_permit
-- ----------------------------
DROP TABLE IF EXISTS `tm_role_module_permit`;
CREATE TABLE `tm_role_module_permit`  (
  `ROLEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色id',
  `MODULEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '菜单id',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`ROLEID`, `MODULEID`) USING BTREE,
  INDEX `IDX_ROLE_PERMIT_R`(`ROLEID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色 菜单资源权限表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_role_org_relation
-- ----------------------------
DROP TABLE IF EXISTS `tm_role_org_relation`;
CREATE TABLE `tm_role_org_relation`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `ROLEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ORGID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_CREATETIME` timestamp NULL DEFAULT NULL,
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_UPDATETIME` timestamp NULL DEFAULT NULL,
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_ORGID` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_EFFECTFLAG` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD2` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_role_remind_relate
-- ----------------------------
DROP TABLE IF EXISTS `tm_role_remind_relate`;
CREATE TABLE `tm_role_remind_relate`  (
  `RELATE_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联ID',
  `RELATE_TYPE` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联类型： 01 角色  02 用户',
  `ROLE_USER_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联类型为 01 为角色ID, 为02 位用户ID',
  `REMIND_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '字典、提醒类型',
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `REMARK` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  PRIMARY KEY (`RELATE_TYPE`, `RELATE_ID`, `REMIND_TYPE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色/用户提醒配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_rule_element
-- ----------------------------
DROP TABLE IF EXISTS `tm_rule_element`;
CREATE TABLE `tm_rule_element`  (
  `ELEMENT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '元素ID',
  `ELEMENT_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '元素中文名称',
  `ELEMENT_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '元素代码',
  `ELEMENT_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '元素类型 TEXT - 文本 NUM - 数字 BOOLEAN - 布尔 MONEY - 金额',
  `ELEMENT_SCALE` int NULL DEFAULT -1 COMMENT '精度 计算时浮点数时的位数 -1 不做转换',
  `BUSINESSTYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型',
  `COMPUTE_TYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '计算方式A 固定值 B表达式  G字典 H 自定义枚举(枚举内部不能再定义字典)',
  `ELEMENT_TEXT` varchar(5120) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素内容(ABCDEF)',
  `ELEMENT_DICT` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素字典',
  `TM_EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2 ',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `ELEMENT_CLASS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素分类',
  `ELEMENT_SUB_CLASS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素子分类',
  `IS_RECALCULATE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否重新计算，Y是 N否',
  PRIMARY KEY (`ELEMENT_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '规则元素定义表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_rule_element_relate
-- ----------------------------
DROP TABLE IF EXISTS `tm_rule_element_relate`;
CREATE TABLE `tm_rule_element_relate`  (
  `RELATE_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联ID',
  `ELEMENT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '元素ID',
  `RELATE_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '枚举代码',
  `RELATE_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '枚举名称',
  `COMPUTE_TYPE` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '计算方式 A - 固定值 B - 表达式',
  `RELATE_TEXT` varchar(5120) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '元素内容(ABCDEF)',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`RELATE_ID`) USING BTREE,
  INDEX `IDX_ELEMENT_ID_CODE`(`ELEMENT_ID` ASC, `RELATE_CODE` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '规则元素关联信息(枚举)' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_rule_scene
-- ----------------------------
DROP TABLE IF EXISTS `tm_rule_scene`;
CREATE TABLE `tm_rule_scene`  (
  `SCENE_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景ID',
  `SCENE_SCOPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景范围 comm - 公共场景 assign - 指定机构',
  `SCENE_USE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '场景用途',
  `ORGID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '指定机构号(scope=assign)',
  `BUSINESSTYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型',
  `SCENE_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景名称',
  `SCENE_DESC` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景描述',
  `ELEMENT_CODES` varchar(5120) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '场景元素集合(逗号分隔)',
  `RULE_MONITOR` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'N' COMMENT '是否记录相关数据',
  `RULE_TOTAL_TIME` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'N' COMMENT '是否统计时长(单位ms)',
  `TM_EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1 场景用途字段',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `ELEMENT_CLASS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素分类',
  `ELEMENT_SUB_CLASS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '元素子分类',
  `IS_RECALCULATE` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否重新计算，Y是 N否',
  `SCENE_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '场景编码',
  PRIMARY KEY (`SCENE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '规则场景定义表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_rule_scene_relate
-- ----------------------------
DROP TABLE IF EXISTS `tm_rule_scene_relate`;
CREATE TABLE `tm_rule_scene_relate`  (
  `RELATE_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '关联ID',
  `SCENE_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景ID',
  `SCENE_EXPR` varchar(5120) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '场景表达式',
  `SCENE_EXPR_NAME` varchar(5120) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '场景表达式中文名称HTML',
  `SCENE_JSON_EXPR` varchar(5120) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '前端存储的json串信息',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2 ',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  PRIMARY KEY (`RELATE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '规则场景定义关联表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sttc_datadict
-- ----------------------------
DROP TABLE IF EXISTS `tm_sttc_datadict`;
CREATE TABLE `tm_sttc_datadict`  (
  `CLSNO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分类代码',
  `ITEMCODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '项目代码',
  `ORDERNO` int NULL DEFAULT 1,
  `CNNAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `ENNAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `REMARK` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `TM_FLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '启用禁用 E D ',
  `MNTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'Y' COMMENT '可维护标　? Y 　?N 不可',
  `CREATEDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '插入时间',
  `CREATEUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '数据有效标识  D 删除 A 新建 E 有效',
  `DEFAULTVALUE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '是否是此字典的默认值',
  `busitype_filter` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`CLSNO`, `ITEMCODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '公共_静态参数对照表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sttc_datadict_fliter
-- ----------------------------
DROP TABLE IF EXISTS `tm_sttc_datadict_fliter`;
CREATE TABLE `tm_sttc_datadict_fliter`  (
  `CLSNO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分类代码',
  `ITEMCODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '项目代码',
  `ORDERNO` int NULL DEFAULT NULL COMMENT '排序',
  `CNNAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '名称',
  `TM_FLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '启用禁用 E D ',
  `BUSITYPE_FILTER` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务类型过滤',
  PRIMARY KEY (`CLSNO`, `ITEMCODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '业务类型字典表可过滤' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sttc_datalist
-- ----------------------------
DROP TABLE IF EXISTS `tm_sttc_datalist`;
CREATE TABLE `tm_sttc_datalist`  (
  `CLSNO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '编号',
  `CLSNAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类名称',
  `FLAG` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'STTC_DATA 公共参数 TB 等',
  `TBNAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'TB名称',
  `TM_FLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '启用 禁用表示 E - 启用 D - 禁用',
  `MNTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'Y' COMMENT '参数类型  Y 可维　?N 不可',
  `SYSID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '系统id',
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '数据有效标识',
  PRIMARY KEY (`CLSNO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '字典主表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sttc_gzjy_dict1
-- ----------------------------
DROP TABLE IF EXISTS `tm_sttc_gzjy_dict1`;
CREATE TABLE `tm_sttc_gzjy_dict1`  (
  `YWLX` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '业务类型',
  `JYFX` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '交易方向',
  `SFFX_XJ` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '现金收付方向',
  `SFFX_ZQ` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '证券收付方向',
  `BEIZHU` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '备注',
  `SOURCE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '业务类型来源',
  PRIMARY KEY (`YWLX`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '估值交易配置表一对一' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sttc_gzjy_dict2
-- ----------------------------
DROP TABLE IF EXISTS `tm_sttc_gzjy_dict2`;
CREATE TABLE `tm_sttc_gzjy_dict2`  (
  `YWLX` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '业务类型',
  `JYFX` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '交易方向',
  `SFFX_XJ` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '现金收付方向',
  `SFFX_ZQ` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '证券收付方向',
  `BEIZHU` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '备注',
  PRIMARY KEY (`YWLX`, `JYFX`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '估值交易配置表一对二' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sttc_gzkm_dict
-- ----------------------------
DROP TABLE IF EXISTS `tm_sttc_gzkm_dict`;
CREATE TABLE `tm_sttc_gzkm_dict`  (
  `KMDMQZ_BZW` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '科目代码前缀/标志位',
  `KMDMHZ` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '科目代码后缀',
  `ZC_FZ` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资产/负债',
  `KMMXLB` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '科目明细类别',
  `ZCLX` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资产类型',
  `REMARK` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`KMDMQZ_BZW`, `KMMXLB`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '估值科目配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sttc_gzsykm_dict
-- ----------------------------
DROP TABLE IF EXISTS `tm_sttc_gzsykm_dict`;
CREATE TABLE `tm_sttc_gzsykm_dict`  (
  `KMDMQZ` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '科目代码前缀',
  `SYLX` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '损益类型',
  `ZCLX` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '资产类型',
  `REMARK` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`KMDMQZ`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '估值损益科目配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sys_log
-- ----------------------------
DROP TABLE IF EXISTS `tm_sys_log`;
CREATE TABLE `tm_sys_log`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '日志编号',
  `LOGTYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'operator' COMMENT '日志类型 login - 登录日志  operator - 操作日志',
  `OPTYPE` varchar(34) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作类型 用户自定义 导入 导出 新增 修改 删除  强退 授权 无明确操作类型',
  `MODULENAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '系统模块名称',
  `REQUESTDESC` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '请求描述',
  `STARTTIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作开始时间',
  `OPMETHOD` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作类和方法',
  `USERAGENT` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '浏览器类型信息(系统信息)',
  `REQUESTURL` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '请求地址',
  `REQUESTMETHOD` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '请求方式 PUT GET POST DELETE ',
  `REQUESTPARAM` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '请求参数',
  `RESPONSERESULT` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '返回结果',
  `HOSTIP` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '主机地址',
  `OPADDR` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作地点',
  `OPSTATUS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作状态  success- 正常  fail - 失败',
  `ENDTIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作结束时间',
  `SUMTIME` decimal(34, 6) NULL DEFAULT NULL COMMENT '请求总耗时(毫秒)',
  `OPUSERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人员',
  `OPUSERIDNM` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人名称',
  `OPORGID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人机构',
  `OPORGIDNM` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作机构名称',
  `TM_FIELD1` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `SYS_DATE` date NULL DEFAULT NULL,
  `EXCEPTIONMSG` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  PRIMARY KEY (`ID`) USING BTREE,
  INDEX `IDX_SYS_LOG_STATUS`(`OPSTATUS` ASC) USING BTREE,
  INDEX `IDX_SYS_LOG_REQUESTURL`(`REQUESTURL` ASC) USING BTREE,
  INDEX `IDX_SYS_LOG_ORGID`(`OPORGID` ASC) USING BTREE,
  INDEX `IDX_SYS_LOG_TIME`(`STARTTIME` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统日志信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sys_parameter
-- ----------------------------
DROP TABLE IF EXISTS `tm_sys_parameter`;
CREATE TABLE `tm_sys_parameter`  (
  `PARACODE` varchar(64) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL COMMENT '参数code',
  `DATATYPE` varchar(10) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '参数类型 SWITCH - 开关 CUSTOM - 自定义',
  `PARANAME` varchar(256) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL,
  `PARAVALUE` varchar(4000) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '参数值',
  `SYSID` varchar(64) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '所属系统',
  `PARACLSNO` varchar(64) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '字典参数 如果类型时字典 这里存字典的CLSNO',
  `REMARK` varchar(1200) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL COMMENT '备注',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT 'E',
  `CREATEDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `CREATEUSER` varchar(64) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL,
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL,
  `FIELD1` varchar(32) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL,
  `FIELD2` varchar(64) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL,
  `FIELD3` varchar(64) CHARACTER SET utf8 COLLATE utf8_general_ci NULL DEFAULT NULL,
  PRIMARY KEY (`PARACODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_general_ci COMMENT = '系统配置参数表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sys_role
-- ----------------------------
DROP TABLE IF EXISTS `tm_sys_role`;
CREATE TABLE `tm_sys_role`  (
  `ROLEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色ID',
  `ROLENAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色名',
  `ORGID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '机构号',
  `ROLETYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'A' COMMENT '角色类型 1 - 前台  3 - 中台  4 - 后台  2-技术 5 - 审批  TMCLS',
  `TMFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '启用禁用标志 E - 启用 D - 禁用',
  `SHAREFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'N' COMMENT '是否共享 YN',
  `DESCRIPTION` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '角色描述',
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '数据有效标识 [ \'E\',  \'已办结\' \'D\',  \'无效\']',
  PRIMARY KEY (`ROLEID`) USING BTREE,
  INDEX `IDX_TM_SYS_ROLE_ORGID`(`ORGID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统_角色表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sys_services
-- ----------------------------
DROP TABLE IF EXISTS `tm_sys_services`;
CREATE TABLE `tm_sys_services`  (
  `SERVICEURL` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务URL  去除contextpath的路径 不可更改',
  `APPLICATIONNM` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '服务所在的应用名称 从加载服务的 spring.application.name 获取 为了后续微服务可在此处动态调整 不可更改\n            ',
  `REQUESTMETHOD` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '服务请求方式 不可更改 POST GET DELETE ',
  `SERVICENM` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '服务名称',
  `SERVICEDESC` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '服务描述',
  `AUTHENTICATIONFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'Y' COMMENT '是否需要认证标志 YN',
  `CLIENTNAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客户端名称 为了微服务使用 API服务调用',
  `CLIENTURL` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '服务api间的远程调用URL 地址 例如FeignClient 的 URL 配置 如果配置了 URL 那么FeignClient中的 name就不在起作用  为了微服务使用',
  `TMFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '禁用标志 E - 启用 D - 禁用',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '服务状态 E - 正常 D - 删除',
  `TM_FEILD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FEILD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FEILD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `TM_FEILD4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段4',
  `TM_FEILD5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段5',
  PRIMARY KEY (`SERVICEURL`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统服务表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sys_userrole
-- ----------------------------
DROP TABLE IF EXISTS `tm_sys_userrole`;
CREATE TABLE `tm_sys_userrole`  (
  `USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户ID',
  `ROLEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色ID',
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '数据有效标识',
  PRIMARY KEY (`USERID`, `ROLEID`) USING BTREE,
  INDEX `IDX_SYS_USERROLE_USERID`(`USERID` ASC, `EFFECTFLAG` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统_用户角色表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_system
-- ----------------------------
DROP TABLE IF EXISTS `tm_system`;
CREATE TABLE `tm_system`  (
  `SYS_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'SYS_CODE-SYS_ORIGIN (系统编号和系统接入方式拼接)',
  `SYS_CODE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '系统编号',
  `SYS_ORIGIN` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '系统接入方式',
  `SYS_NAME` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '系统名称',
  `SYS_ICON` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '系统图标位置',
  `SYS_BACK_ICON` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '系统背景图表',
  `SYS_ICON_COLOR` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '系统图表',
  `SYS_BACK_COLOR` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '系统背景色',
  `TM_FLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '启用/禁用标志 E - 启用 D - 禁用',
  `URLPATH` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外链链接',
  `ROUTERFLAG` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '路由标识',
  `ORDE` int NULL DEFAULT 1 COMMENT '排序',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '有效标识 \'E\' - 有效 \'D\' - 失效',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `SYS_TYPE` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`SYS_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统定义表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_user_ext
-- ----------------------------
DROP TABLE IF EXISTS `tm_user_ext`;
CREATE TABLE `tm_user_ext`  (
  `ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `USERID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `PORTRAIT` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `EMAIL` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `PHONE` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LSTLOGINTIME` timestamp NULL DEFAULT NULL,
  `FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD2` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `FIELD3` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `USERNAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `SEX` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `IDCARD` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `LAST_PWD_MODIFY` date NULL DEFAULT NULL,
  `SEND_NUMBER` decimal(10, 0) NULL DEFAULT NULL,
  PRIMARY KEY (`USERID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_user_lock
-- ----------------------------
DROP TABLE IF EXISTS `tm_user_lock`;
CREATE TABLE `tm_user_lock`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'UUID主键',
  `USER_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户ID',
  `ERROR_COUNT` int NULL DEFAULT NULL COMMENT '密码错误次数',
  `LOCK_TYPE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '锁定类型：LOGIN_FAILURE, ADMIN_LOCK, PASSWORD_SPRAYING_LOCK等',
  `LOCK_REASON` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '锁定原因',
  `LOCK_START_TIME` timestamp NULL DEFAULT NULL COMMENT '锁定开始时间',
  `LOCK_DURATION` int NULL DEFAULT NULL COMMENT '锁定时长（分钟）',
  `LOCK_END_TIME` timestamp NULL DEFAULT NULL COMMENT '锁定结束时间',
  `UNLOCK_TIME` timestamp NULL DEFAULT NULL COMMENT '实际解锁时间',
  `UNLOCK_REASON` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '解锁原因',
  `IP_ADDRESS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `USER_STATUS` tinyint NULL DEFAULT NULL COMMENT '状态：1-锁定中 0-已解锁',
  `TM_CREATETIME` timestamp NOT NULL COMMENT '创建时间',
  `TM_UPDATETIME` timestamp NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE,
  INDEX `IDX_USER_STATUS`(`USER_ID` ASC, `USER_STATUS` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户锁定记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_user_system_permit
-- ----------------------------
DROP TABLE IF EXISTS `tm_user_system_permit`;
CREATE TABLE `tm_user_system_permit`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户ID',
  `SYS_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '系统id',
  `SYSTEMDEFAULT` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用户默认选择的系统 - 如果有默认 进入系统可不比选择系统',
  `TM_FLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '禁用标志 E - 启用 D - 禁用',
  `TM_CREATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `TM_CREATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构ID',
  `TM_UPDATETIME` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改日期',
  `TM_UPDATER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '修改人',
  `TM_FIELD1` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段1',
  `TM_FIELD2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段2',
  `TM_FIELD3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段3',
  `TM_FEILD4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段4',
  `TM_FEILD5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备用字段5',
  PRIMARY KEY (`ID`) USING BTREE,
  INDEX `IDX_USER_SYSTEM`(`USERID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户系统权限表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_user_view_tree
-- ----------------------------
DROP TABLE IF EXISTS `tm_user_view_tree`;
CREATE TABLE `tm_user_view_tree`  (
  `id` int NOT NULL AUTO_INCREMENT,
  `user_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `page_id` int NULL DEFAULT NULL,
  `page_eng_name` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `page_cn_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `page_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `page_param` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `page_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `page_data` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `page_height` int NULL DEFAULT NULL,
  `page_width` int NULL DEFAULT NULL,
  `page_count` int NULL DEFAULT NULL,
  `tab_id` int NOT NULL,
  `tab_eng_name` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `tab_cn_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `tab_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `tab_param` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `tab_data` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `tab_height` int NULL DEFAULT NULL,
  `tab_width` int NULL DEFAULT NULL,
  `tab_count` int NULL DEFAULT NULL,
  `tab_order` int NULL DEFAULT NULL,
  `card_id` int NULL DEFAULT NULL,
  `card_eng_name` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_cn_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `class_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `card_param` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_data` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `card_height` int NULL DEFAULT NULL,
  `card_width` int NULL DEFAULT NULL,
  `card_count` int NULL DEFAULT NULL,
  `card_api` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_from` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `card_order` int NULL DEFAULT NULL,
  `column1` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `column2` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `column3` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `column4` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `column5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1618 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tmp_importing_customer
-- ----------------------------
DROP TABLE IF EXISTS `tmp_importing_customer`;
CREATE TABLE `tmp_importing_customer`  (
  `customer_id` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `customer_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`customer_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for trd_product_deal
-- ----------------------------
DROP TABLE IF EXISTS `trd_product_deal`;
CREATE TABLE `trd_product_deal`  (
  `TRADE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '交易编号',
  `BUSI_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '业务类型，债券交易、产品交易，估值核算专用',
  `FINPROD_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '金融产品代码',
  `FINPROD_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '金融产品类型（估值核算），债券、理财产品、基金、理财产品模板、理财产品分层',
  `FINPROD_TYPE2` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '金融产品类型（投管分类），债券、理财产品、基金、理财产品模板、理财产品分层',
  `BRANCH` int NULL DEFAULT NULL COMMENT '分支序号',
  `TRADE_DATE` datetime NULL DEFAULT NULL COMMENT '交易日期',
  `VDATE` datetime NULL DEFAULT NULL COMMENT '起息日',
  `MDATE` datetime NULL DEFAULT NULL COMMENT '到期日',
  `SETTLE_DATE` datetime NULL DEFAULT NULL COMMENT '交割日期',
  `SETTLE_SPEED` int NULL DEFAULT NULL COMMENT '清算速度',
  `CCY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '交易币种',
  `CPRICE_DATE` datetime NULL DEFAULT NULL COMMENT '净值日期',
  `UNIT_CPRICE` decimal(30, 14) NULL DEFAULT NULL COMMENT '单位净价',
  `UNIT_INT` decimal(30, 14) NULL DEFAULT NULL COMMENT '单位利息',
  `UNIT_FPRICE` decimal(30, 14) NULL DEFAULT NULL COMMENT '单位全价',
  `PAR_VALUE` decimal(30, 14) NULL DEFAULT NULL COMMENT '单位面值，债券100或者当前面值(还本前)，其他资产1',
  `CPRICE_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '净价总额',
  `SHARE_AMT` decimal(30, 4) NULL DEFAULT NULL COMMENT '交易份额，债券数量等',
  `PRIN_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '交易本金，债券券面等',
  `INT_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '利息总额',
  `FPRICE_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '全价总额',
  `FEE_AMT_PAY` decimal(30, 2) NULL DEFAULT NULL COMMENT '随交易支付费用',
  `TRADE_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '交易金额',
  `FEE_AMT_UNPAY` decimal(30, 2) NULL DEFAULT NULL COMMENT '未随交易支付费用',
  `FEE_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '总交易费用',
  `PS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '交易方向，买入、卖出、收息、还本、申购、赎回等',
  `YIELD` decimal(30, 14) NULL DEFAULT NULL COMMENT '到期收益率',
  `EXER_YIELD` decimal(30, 14) NULL DEFAULT NULL COMMENT '行权收益率',
  `INV_AIM` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '投资目的',
  `TRADE_STATUS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '交易状态，初始、撤销',
  `IS_CANCEL` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT 'N' COMMENT '是否已撤销，默认“否”，在交易发生撤销时更新成“是”',
  `P_TRADE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '原交易编号，撤销时存原来的交易编号',
  `IS_CLEAN` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否结清，收息付费时用',
  `TOTLE_TRADE_ID` varchar(33) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '汇总交易编号',
  `R_TRADE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '反向交易编号',
  `B_TRADE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '前置交易编号，记录该交易的前置交易编号。比如申购确认时存申购申请交易编号',
  `CHL_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '渠道/通道代码',
  `COUNTER_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '交易对手',
  `IS_OUT_TRADE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否外部交易，是、否',
  `TRADE_MARKET` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '交易场所，银行间、上交所、深交所、柜面等',
  `TRADE_PLAT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '交易平台，银行间、上交所固定收益平台、上交所大宗交易平台、深交所大宗平台、深交所综合协议交易平台、其他等',
  `TRADE_MARKET_MODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '交易市场，一级市场、二级市场',
  `TRADER` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '交易员',
  `COUNTER_TRADER` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '对手方交易员',
  `COUNTER_CONTACT` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '对手方联系方式',
  `SEC_MANAGE_ACCT_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '证券管理户代码',
  `F_TRADE_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '关联系统交易编号',
  `CASH_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '现金流代码，还本、付息、付费等时存对应计划的现金流代码',
  `REGIST_ORG` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '登记托管机构',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CANCEL_REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '撤销说明',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `DELIVERY_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL,
  `PAY_DATE` datetime NULL DEFAULT NULL COMMENT '交付日',
  `SALE_CODE` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '销售代码',
  `ACCR_NUM` decimal(30, 4) NULL DEFAULT NULL COMMENT '计提份额',
  `TG_BUSI_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '投管业务类型',
  `PS_PAYMENT` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '收付方向',
  `SEAT_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '席位号',
  `R_INV_AIM` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '反向交易投资目的',
  PRIMARY KEY (`TRADE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '金融产品交易' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for trd_product_deal_add
-- ----------------------------
DROP TABLE IF EXISTS `trd_product_deal_add`;
CREATE TABLE `trd_product_deal_add`  (
  `TRADE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '交易编号',
  `PORTFOLIO_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '投资组合代码',
  `CUSTOM_CASH_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '自定义现金流类型',
  `GEN_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '生成方式：接口接入、画面录入、批处理生成',
  `PUR_CFM_DATE` datetime NULL DEFAULT NULL COMMENT '预计申购确认日',
  `RED_CFM_DATE` datetime NULL DEFAULT NULL COMMENT '预计赎回到账日',
  `REG_DATE` datetime NULL DEFAULT NULL COMMENT '权益登记日',
  `BONUS_CFM_DATE` datetime NULL DEFAULT NULL COMMENT '预计分红日',
  `ENTRUST_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '委托代码',
  `PAY_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '支付类型，交易方向为分红除权时填写，红利再投、现金分红',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  `RED_PROFIT` decimal(30, 2) NULL DEFAULT NULL COMMENT '赎回收益',
  `RED_COST` decimal(30, 2) NULL DEFAULT NULL COMMENT '赎回成本',
  `REG_DATE_AMT` decimal(30, 4) NULL DEFAULT NULL,
  `MP_FINPROD_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '主协议金融产品代码',
  `MP_BRANCH` int NULL DEFAULT NULL COMMENT '主协议分支序号',
  `DEAL_MODE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '处理模式',
  `EXC_DEAL_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '外汇交易类型',
  `CUR_PAIR` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '货币对',
  `TERM_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '期限品种',
  `USD_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '折美元金额',
  `OUR_ROLE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '我方角色',
  `QUOT_PRE` decimal(30, 2) NULL DEFAULT NULL COMMENT '报价精度',
  `PRICED_DATE` datetime NULL DEFAULT NULL COMMENT '定价日',
  `PRICED_DATE_RATE` decimal(30, 14) NULL DEFAULT NULL COMMENT '定价日即期汇率',
  `DIF_PAY_AMT` decimal(30, 2) NULL DEFAULT NULL COMMENT '差额收付金额',
  `DIF_PAY_CCY` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '差额收付币种',
  `DIF_PS` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '差额收付方向',
  `LOCK_MDATE` datetime NULL DEFAULT NULL COMMENT '锁定期截止日',
  `WITH_LOCK_PERIOD` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否有锁定期',
  `REF_RATE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '差额交割参考汇率',
  `DEVIATION` decimal(30, 14) NULL DEFAULT NULL COMMENT '偏离度',
  `ASSET_RECOMMAND_ORG` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '资产推荐方',
  `PURCH_MODLE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '申购方式，网上申购、网下申购',
  `PURCH_TYPE` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '申购类型，优先配售、普通申购',
  `PURCH_DATE` datetime NULL DEFAULT NULL COMMENT '申购日',
  `PUR_PAY_DATE` datetime NULL DEFAULT NULL COMMENT '预计申购缴款日',
  `DEPOSIT_AMT` decimal(30, 4) NULL DEFAULT NULL COMMENT '保证金金额',
  `TERMINATE_RATE` decimal(30, 4) NULL DEFAULT NULL COMMENT '提前终止利率',
  `PENALTY_INTAMT` decimal(30, 4) NULL DEFAULT NULL COMMENT '罚息金额',
  `EXP_CON_VALUE` decimal(30, 2) NULL DEFAULT NULL COMMENT '预计转股价值',
  `SPO_SHARE_NUM` decimal(30, 4) NULL DEFAULT NULL COMMENT '零星股数',
  `FIRST_UNIT_CPRICE3` decimal(30, 14) NULL DEFAULT NULL COMMENT '正股价',
  `PREB` decimal(30, 14) NULL DEFAULT NULL COMMENT '转股溢价率',
  `PREC` decimal(30, 14) NULL DEFAULT NULL COMMENT '纯债溢价率',
  `RELEASE_STATUS` varchar(2) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '释放状态',
  `IS_CASHSET` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否现金交割',
  `IS_MANUAL_RELEASE` varchar(2) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '是否手工释放',
  `R_FINPROD_ID` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '转换资产代码',
  PRIMARY KEY (`TRADE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '金融产品交易附属表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for user_download_task
-- ----------------------------
DROP TABLE IF EXISTS `user_download_task`;
CREATE TABLE `user_download_task`  (
  `REQUEST_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键，对应前端请求值，唯一值',
  `USER_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户ID',
  `FILE_NAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '下载的文件名',
  `FILE_DATA_SIZE` int NULL DEFAULT NULL COMMENT '文件数据数量',
  `TOTAL_DATA_SIZE` bigint NULL DEFAULT NULL COMMENT '总数据量，用于模拟计算进度',
  `CURRENT_PROGRESS` decimal(30, 4) NOT NULL DEFAULT 0.0000 COMMENT '当前进度',
  `STATUS` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'running' COMMENT '状态',
  `CREATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`REQUEST_ID`) USING BTREE,
  INDEX `idx_user_id`(`USER_ID` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户执行下载任务进度' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for user_info
-- ----------------------------
DROP TABLE IF EXISTS `user_info`;
CREATE TABLE `user_info`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `BUSINESS_NO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务编号',
  `EMP_NO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '工号',
  `EMP_NAME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用户姓名',
  `PHONE_NO` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '手机号',
  `ROLE` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '角色',
  `ORG_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构',
  `STATUS` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '状态',
  `TM_EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '有效状态',
  `TM_CREATETIME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建时间',
  `TM_ORGID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属机构',
  `TM_CREATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人',
  `TM_UPDATER` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人',
  `TM_UPDATETIME` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for user_info_change
-- ----------------------------
DROP TABLE IF EXISTS `user_info_change`;
CREATE TABLE `user_info_change`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `OBJ_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '对象编号 包括两种类型：角色编号;用户编号',
  `CHANGE_TIME` timestamp NOT NULL COMMENT '修改的时间',
  `CHANGE_TIMES` int NOT NULL COMMENT '本次修改的次数',
  `CHANGE_USER_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '操作人ID',
  `OPERATE_TYPE` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '操作类型',
  `O_TYPE` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '对象类型 U 用户; R 角色',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'ID' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for user_info_change_detail
-- ----------------------------
DROP TABLE IF EXISTS `user_info_change_detail`;
CREATE TABLE `user_info_change_detail`  (
  `ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ID',
  `PARENT_ID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '父表ID',
  `VARIABLE_FIELD` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '变更字段',
  `VALUE_AFTER_CHANGE` varchar(516) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段变更后的值',
  `VALUE_BEFORE_CHANGE` varchar(516) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '字段变更前的值',
  PRIMARY KEY (`ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'ID' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for user_scale_config
-- ----------------------------
DROP TABLE IF EXISTS `user_scale_config`;
CREATE TABLE `user_scale_config`  (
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

-- ----------------------------
-- Table structure for var_static_factor
-- ----------------------------
DROP TABLE IF EXISTS `var_static_factor`;
CREATE TABLE `var_static_factor`  (
  `FACTOR_ID` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子代码',
  `FACTOR_NAME` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子名称',
  `FACTOR_TYPE` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '因子类型、指数/曲线/...',
  `REMARK` text CHARACTER SET utf8 COLLATE utf8_bin NULL COMMENT '备注',
  `CREATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '创建人',
  `CREATE_DEPT` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '创建部门',
  `CREATE_TIME` datetime NOT NULL COMMENT '创建时间',
  `UPDATE_USER` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '更新人',
  `UPDATE_TIME` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`FACTOR_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'Var模板静态因子库' ROW_FORMAT = Dynamic;

-- ----------------------------
-- View structure for v_class_info
-- ----------------------------
DROP VIEW IF EXISTS `v_class_info`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `v_class_info` AS with recursive `tmpt` (`code`,`type_name`,`fathernode`,`TREE_LEVEL`,`level_link`,`level_link_name`,`order_no`,`is_tag`,`tag_type`,`INV_AIM`) as (select `cjc_class_info`.`CODE` AS `code`,`cjc_class_info`.`TYPE_NAME` AS `type_name`,`cjc_class_info`.`FATHERNODE` AS `fathernode`,1 AS `TREE_LEVEL`,cast(concat(`cjc_class_info`.`ORDER_NO`,'@',`cjc_class_info`.`CODE`) as char(1024) charset utf8) AS `level_link`,cast(`cjc_class_info`.`TYPE_NAME` as char(1024) charset utf8) AS `level_link_name`,`cjc_class_info`.`ORDER_NO` AS `order_no`,`cjc_class_info`.`IS_TAG` AS `is_tag`,`cjc_class_info`.`TAG_TYPE` AS `tag_type`,`cjc_class_info`.`INV_AIM` AS `INV_AIM` from `cjc_class_info` where (`cjc_class_info`.`FATHERNODE` = '0') union all select `jbt`.`CODE` AS `code`,`jbt`.`TYPE_NAME` AS `type_name`,`jbt`.`FATHERNODE` AS `fathernode`,(`tmpt_1`.`TREE_LEVEL` + 1) AS `TREE_LEVEL`,cast(concat(convert(`tmpt_1`.`level_link` using utf8mb4),',',`jbt`.`ORDER_NO`,'@',`jbt`.`CODE`) as char(1024) charset utf8) AS `level_link`,cast(concat(convert(`tmpt_1`.`level_link_name` using utf8mb4),',',`jbt`.`TYPE_NAME`) as char(1024) charset utf8) AS `level_link_name`,`jbt`.`ORDER_NO` AS `order_no`,`jbt`.`IS_TAG` AS `is_tag`,`jbt`.`TAG_TYPE` AS `tag_type`,`jbt`.`INV_AIM` AS `INV_AIM` from (`cjc_class_info` `jbt` join `tmpt` `tmpt_1` on((`tmpt_1`.`code` = `jbt`.`FATHERNODE`)))) select `tmpt`.`code` AS `code`,`tmpt`.`type_name` AS `type_name`,`tmpt`.`fathernode` AS `fathernode`,`tmpt`.`TREE_LEVEL` AS `TREE_LEVEL`,`tmpt`.`level_link` AS `level_link`,`tmpt`.`level_link_name` AS `level_link_name`,`tmpt`.`order_no` AS `order_no`,`tmpt`.`is_tag` AS `is_tag`,`tmpt`.`tag_type` AS `tag_type`,`tmpt`.`INV_AIM` AS `INV_AIM` from `tmpt`;

-- ----------------------------
-- View structure for v_class_info_20251027_bf
-- ----------------------------
DROP VIEW IF EXISTS `v_class_info_20251027_bf`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `v_class_info_20251027_bf` AS with recursive `tmpt` (`code`,`type_name`,`fathernode`,`TREE_LEVEL`,`level_link`,`level_link_name`,`order_no`) as (select `cjc_class_info`.`CODE` AS `code`,`cjc_class_info`.`TYPE_NAME` AS `type_name`,`cjc_class_info`.`FATHERNODE` AS `fathernode`,1 AS `TREE_LEVEL`,cast(concat(`cjc_class_info`.`ORDER_NO`,'@',`cjc_class_info`.`CODE`) as char(256) charset utf8mb4) AS `level_link`,`cjc_class_info`.`TYPE_NAME` AS `level_link_name`,`cjc_class_info`.`ORDER_NO` AS `order_no` from `cjc_class_info` where (`cjc_class_info`.`FATHERNODE` = '0') union all select `jbt`.`CODE` AS `code`,`jbt`.`TYPE_NAME` AS `type_name`,`jbt`.`FATHERNODE` AS `fathernode`,(`tmpt_1`.`TREE_LEVEL` + 1) AS `TREE_LEVEL`,cast(concat(`tmpt_1`.`level_link`,',',`jbt`.`ORDER_NO`,'@',`jbt`.`CODE`) as char(256) charset utf8mb4) AS `level_link`,concat(`tmpt_1`.`level_link_name`,',',`jbt`.`TYPE_NAME`) AS `level_link_name`,`jbt`.`ORDER_NO` AS `order_no` from (`cjc_class_info` `jbt` join `tmpt` `tmpt_1`) where (`tmpt_1`.`code` = `jbt`.`FATHERNODE`)) select `tmpt`.`code` AS `code`,`tmpt`.`type_name` AS `type_name`,`tmpt`.`fathernode` AS `fathernode`,`tmpt`.`TREE_LEVEL` AS `TREE_LEVEL`,`tmpt`.`level_link` AS `level_link`,`tmpt`.`level_link_name` AS `level_link_name`,`tmpt`.`order_no` AS `order_no` from `tmpt`;

-- ----------------------------
-- View structure for v_class_info_old
-- ----------------------------
DROP VIEW IF EXISTS `v_class_info_old`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `v_class_info_old` AS with recursive `tmpt` (`code`,`type_name`,`fathernode`,`TREE_LEVEL`,`level_link`,`level_link_name`,`order_no`) as (select `cjc_class_info`.`CODE` AS `code`,`cjc_class_info`.`TYPE_NAME` AS `type_name`,`cjc_class_info`.`FATHERNODE` AS `fathernode`,1 AS `TREE_LEVEL`,cast(concat(`cjc_class_info`.`ORDER_NO`,'@',`cjc_class_info`.`CODE`) as char(256) charset utf8mb4) AS `level_link`,`cjc_class_info`.`TYPE_NAME` AS `level_link_name`,`cjc_class_info`.`ORDER_NO` AS `order_no` from `cjc_class_info` where (`cjc_class_info`.`FATHERNODE` = '0') union all select `jbt`.`CODE` AS `code`,`jbt`.`TYPE_NAME` AS `type_name`,`jbt`.`FATHERNODE` AS `fathernode`,(`tmpt_1`.`TREE_LEVEL` + 1) AS `TREE_LEVEL`,cast(concat(`tmpt_1`.`level_link`,',',`jbt`.`ORDER_NO`,'@',`jbt`.`CODE`) as char(256) charset utf8mb4) AS `level_link`,concat(`tmpt_1`.`level_link_name`,',',`jbt`.`TYPE_NAME`) AS `level_link_name`,`jbt`.`ORDER_NO` AS `order_no` from (`cjc_class_info` `jbt` join `tmpt` `tmpt_1`) where (`tmpt_1`.`code` = `jbt`.`FATHERNODE`)) select `tmpt`.`code` AS `code`,`tmpt`.`type_name` AS `type_name`,`tmpt`.`fathernode` AS `fathernode`,`tmpt`.`TREE_LEVEL` AS `TREE_LEVEL`,`tmpt`.`level_link` AS `level_link`,`tmpt`.`level_link_name` AS `level_link_name`,`tmpt`.`order_no` AS `order_no` from `tmpt`;

-- ----------------------------
-- Triggers structure for table jxd_datamodel_field
-- ----------------------------
DROP TRIGGER IF EXISTS `trigger_delete_datamodel_field`;
delimiter ;;
CREATE TRIGGER `trigger_delete_datamodel_field` BEFORE DELETE ON `jxd_datamodel_field` FOR EACH ROW begin
INSERT INTO jxd_datamodel_field_backup
(SEQ_NO, FIELD_KEY, FIELD_ALIAS, FIELD_LABEL, FIELD_TYPE, FIELD_DESC, model_code, back_func, field_hide, operating_type, operating_time)
values(OLD.SEQ_NO, OLD.FIELD_KEY, OLD.FIELD_ALIAS, OLD.FIELD_LABEL, OLD.FIELD_TYPE, OLD.FIELD_DESC, OLD.model_code, OLD.back_func, OLD.field_hide, 'delete', NOW());
end
;;
delimiter ;

-- ----------------------------
-- Triggers structure for table jxd_datamodel_readinfo
-- ----------------------------
DROP TRIGGER IF EXISTS `trigger_delete_datamodel_readinfo`;
delimiter ;;
CREATE TRIGGER `trigger_delete_datamodel_readinfo` BEFORE DELETE ON `jxd_datamodel_readinfo` FOR EACH ROW begin
INSERT INTO jxd_datamodel_readinfo_backup
(SEQ_NO, READINFO_ID, DATASOURCE_ID, DBTYPE, `SQL`, model_code,operating_type, operating_time)
values(OLD.SEQ_NO, OLD.READINFO_ID, OLD.DATASOURCE_ID, OLD.DBTYPE, OLD.`SQL`, OLD.model_code, 'delete', NOW());
end
;;
delimiter ;

-- ----------------------------
-- Triggers structure for table jxd_datamodel_single
-- ----------------------------
DROP TRIGGER IF EXISTS `trigger_update_datamodel_single`;
delimiter ;;
CREATE TRIGGER `trigger_update_datamodel_single` BEFORE UPDATE ON `jxd_datamodel_single` FOR EACH ROW begin
insert
	into
	jxd_datamodel_single_backup (MODEL_CODE,
	CLASS_INFO_ID,
	MODEL_NAME,
	IND_LEVEL,
	MODEL_DESC,
	MODEL_TYPE,
	READ_DB_TYPE,
	WRITE_DB_TYPE,
	field_id,
	readinfo_id,
	writeinfo_id,
	params_id,
	is_append,
	CREATE_USER,
	CREATE_DEPT,
	CREATE_TIME,
	UPDATE_USER,
	UPDATE_TIME,
	bkcol,
	is_bigdata_model,
	operating_type,
	operating_time)
values(OLD.MODEL_CODE, OLD.CLASS_INFO_ID, OLD.MODEL_NAME, OLD.IND_LEVEL, OLD.MODEL_DESC, OLD.MODEL_TYPE, OLD.READ_DB_TYPE, OLD.WRITE_DB_TYPE, 
OLD.field_id, OLD.readinfo_id, OLD.writeinfo_id, OLD.params_id, OLD.is_append, OLD.CREATE_USER, OLD.CREATE_DEPT, OLD.CREATE_TIME, OLD.UPDATE_USER,
OLD.UPDATE_TIME, OLD.bkcol, OLD.is_bigdata_model, 'update', NOW());
end
;;
delimiter ;

-- ----------------------------
-- Triggers structure for table jxd_datamodel_single
-- ----------------------------
DROP TRIGGER IF EXISTS `trigger_delete_datamodel_single`;
delimiter ;;
CREATE TRIGGER `trigger_delete_datamodel_single` BEFORE DELETE ON `jxd_datamodel_single` FOR EACH ROW begin
insert
	into
	jxd_datamodel_single_backup (MODEL_CODE,
	CLASS_INFO_ID,
	MODEL_NAME,
	IND_LEVEL,
	MODEL_DESC,
	MODEL_TYPE,
	READ_DB_TYPE,
	WRITE_DB_TYPE,
	field_id,
	readinfo_id,
	writeinfo_id,
	params_id,
	is_append,
	CREATE_USER,
	CREATE_DEPT,
	CREATE_TIME,
	UPDATE_USER,
	UPDATE_TIME,
	bkcol,
	is_bigdata_model,
	operating_type,
	operating_time)
values(OLD.MODEL_CODE, OLD.CLASS_INFO_ID, OLD.MODEL_NAME, OLD.IND_LEVEL, OLD.MODEL_DESC, OLD.MODEL_TYPE, OLD.READ_DB_TYPE, OLD.WRITE_DB_TYPE, 
OLD.field_id, OLD.readinfo_id, OLD.writeinfo_id, OLD.params_id, OLD.is_append, OLD.CREATE_USER, OLD.CREATE_DEPT, OLD.CREATE_TIME, OLD.UPDATE_USER,
OLD.UPDATE_TIME, OLD.bkcol, OLD.is_bigdata_model, 'delete', NOW());
end
;;
delimiter ;

-- ----------------------------
-- Triggers structure for table jxd_singlemodel_params
-- ----------------------------
DROP TRIGGER IF EXISTS `trigger_delete_singlemodel_params`;
delimiter ;;
CREATE TRIGGER `trigger_delete_singlemodel_params` BEFORE DELETE ON `jxd_singlemodel_params` FOR EACH ROW begin
INSERT INTO cebrisk.jxd_singlemodel_params_backup
(SEQ_NO, model_code, PARAM_DESC, PARAM_TYPE, PARAM, CRITERIA_LEFT, CALC_METHOD, DEFAULT_VALUE, must_not_empty, operating_type, operating_time)
values(OLD.SEQ_NO, OLD.model_code, OLD.PARAM_DESC, OLD.PARAM_TYPE, OLD.PARAM, OLD.CRITERIA_LEFT, OLD.CALC_METHOD, OLD.DEFAULT_VALUE, OLD.must_not_empty, 'delete', NOW());
end
;;
delimiter ;

SET FOREIGN_KEY_CHECKS = 1;
