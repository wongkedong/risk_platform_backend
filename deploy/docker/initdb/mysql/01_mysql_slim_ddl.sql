-- Phase 3B_A Task 1: MySQL slim DDL for the sandbox.
-- Source: docs/phase0/cebrisk.sql (cebrisk baseline). Retained: 88 core tables.
-- Table names, columns, primary keys, indexes and charsets are preserved verbatim; no foreign key constraints.
SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS cebrisk DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE cebrisk;

-- ============================================================
-- Phase 1 core metadata (jxd_*) (13)
-- ============================================================

-- ----------------------------
-- Table structure for jxd_data_source
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_data_source`  (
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
CREATE TABLE IF NOT EXISTS `jxd_data_ware_info`  (
  `DATA_WARE_ID` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '编号',
  `DATA_SHEET_NAME` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '表名称',
  `DATA_SHEET_DESC` varchar(200) CHARACTER SET utf8 COLLATE utf8_bin NULL DEFAULT NULL COMMENT '表描述',
  `LAST_UPDATE_TIME` datetime NULL DEFAULT NULL COMMENT '最近更新时间',
  `DATA_SHEET_TYPE` tinyint(1) NULL DEFAULT 1 COMMENT '表类型  1：数据仓库表  2：数据标签表',
  PRIMARY KEY (`DATA_WARE_ID`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '数据仓库概览表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_single
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_datamodel_single`  (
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
-- Table structure for jxd_datamodel_field
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_datamodel_field`  (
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
-- Table structure for jxd_datamodel_readinfo
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_datamodel_readinfo`  (
  `SEQ_NO` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `READINFO_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '读入id',
  `DATASOURCE_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据源id',
  `DBTYPE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '数据库类型',
  `SQL` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'sql语句',
  `model_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`SEQ_NO`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_datamodel_dubbo
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_datamodel_dubbo`  (
  `MODEL_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `CLASS_INFO_ID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '目录id',
  `MODEL_NAME` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模型名称',
  `MODEL_DESC` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模型名称',
  `IND_LEVEL` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '汇总结别',
  PRIMARY KEY (`MODEL_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for jxd_dmdubbo_field
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_dmdubbo_field`  (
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
-- Table structure for jxd_singlemodel_params
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_singlemodel_params`  (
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
-- Table structure for jxd_field_dict
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_field_dict`  (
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
-- Table structure for jxd_interfacesource
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_interfacesource`  (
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
-- Table structure for jxd_interfacelog
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_interfacelog`  (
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
-- Table structure for jxd_dubmodel_params
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_dubmodel_params`  (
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
-- Table structure for jxd_datamodel_datasource
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxd_datamodel_datasource`  (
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

-- ============================================================
-- Phase 2 platform foundation (26)
-- ============================================================

-- ----------------------------
-- Table structure for sys_users
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_users`  (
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
-- Table structure for sys_organ
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_organ`  (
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
-- Table structure for tm_sys_role
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_sys_role`  (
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
-- Table structure for tm_sys_userrole
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_sys_userrole`  (
  `USERID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户ID',
  `ROLEID` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色ID',
  `LSTMNTDATE` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
  `LSTMNTUSER` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人员',
  `EFFECTFLAG` varchar(2) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'E' COMMENT '数据有效标识',
  PRIMARY KEY (`USERID`, `ROLEID`) USING BTREE,
  INDEX `IDX_SYS_USERROLE_USERID`(`USERID` ASC, `EFFECTFLAG` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统_用户角色表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_module
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_module`  (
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
CREATE TABLE IF NOT EXISTS `tm_module_btn`  (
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
-- Table structure for tm_role_module_permit
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_role_module_permit`  (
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
-- Table structure for tm_role_btn_permit
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_role_btn_permit`  (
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
-- Table structure for tm_user_lock
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_user_lock`  (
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
-- Table structure for sys_users_pwd_his
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_users_pwd_his`  (
  `USERID` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户id',
  `PWD` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用户密码',
  `TIMES` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '第n次修改',
  PRIMARY KEY (`USERID`, `TIMES`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户历史密码表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_captcha_code
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_captcha_code`  (
  `id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '主键',
  `captcha_value` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'code值',
  `expiration_time` timestamp NOT NULL COMMENT '过期时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for tm_sttc_datadict
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_sttc_datadict`  (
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
-- Table structure for sys_datadict
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_datadict`  (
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
CREATE TABLE IF NOT EXISTS `sys_datadict_list`  (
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
-- Table structure for jxu_datadict
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxu_datadict`  (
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
CREATE TABLE IF NOT EXISTS `jxu_datadict_list`  (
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
-- Table structure for sys_date
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_date`  (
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
-- Table structure for jxu_sys_date
-- ----------------------------
CREATE TABLE IF NOT EXISTS `jxu_sys_date`  (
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
-- Table structure for sys_table_sort
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_table_sort`  (
  `user_id` varchar(64) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '用户ID',
  `table_id` varchar(256) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '表单ID',
  `columns` text CHARACTER SET utf8 COLLATE utf8_bin NULL,
  PRIMARY KEY (`user_id`, `table_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '系统表格排序列' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for li_user_search_condition
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_user_search_condition`  (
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
-- Table structure for tm_user_view_tree
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_user_view_tree`  (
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
-- Table structure for tm_sys_parameter
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_sys_parameter`  (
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
-- Table structure for cjc_view
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_view`  (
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
-- Table structure for export_task
-- ----------------------------
CREATE TABLE IF NOT EXISTS `export_task`  (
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
-- Table structure for user_download_task
-- ----------------------------
CREATE TABLE IF NOT EXISTS `user_download_task`  (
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
-- Table structure for adpt_interfacelog
-- ----------------------------
CREATE TABLE IF NOT EXISTS `adpt_interfacelog`  (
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

-- ============================================================
-- Phase 3A masterdata and integration (26)
-- ============================================================

-- ----------------------------
-- Table structure for cjc_class_info
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_class_info`  (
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
-- Table structure for cjc_class_astrule
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_class_astrule`  (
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
CREATE TABLE IF NOT EXISTS `cjc_class_astrule_logic`  (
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
CREATE TABLE IF NOT EXISTS `cjc_class_astrule_sql`  (
  `TOP_CLASS_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '根节点维度编号',
  `BTN_CLASS_CODE` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '末节点维度编号',
  `TYPE_NAMES` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '维度中文名',
  `SQL_TEXT` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '动态维度SQL',
  PRIMARY KEY (`TOP_CLASS_CODE`, `BTN_CLASS_CODE`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资产维度动态语句' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_info_map
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_class_info_map`  (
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
-- Table structure for cjc_class_data_role
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_class_data_role`  (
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
CREATE TABLE IF NOT EXISTS `cjc_class_data_user`  (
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
-- Table structure for cjc_class_report_map
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_class_report_map`  (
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
-- Table structure for cjc_ast_typename_map
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_ast_typename_map`  (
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
-- Table structure for cjc_class_index_logic
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_class_index_logic`  (
  `INDEX_NAME` varchar(1024) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '主键',
  `INDEX_PARAMS` longtext CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '指标库关联逻辑',
  PRIMARY KEY (`INDEX_NAME`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_bin COMMENT = '指标库关联逻辑表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_class_index_map
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_class_index_map`  (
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
-- Table structure for cjc_class_info_enum_map
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_class_info_enum_map`  (
  `code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标库id',
  `enum_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`code`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '指标库字典关系表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_field_mapper
-- ----------------------------
CREATE TABLE IF NOT EXISTS `sys_field_mapper`  (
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
-- Table structure for cjc_label_cfg
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_label_cfg`  (
  `DATA_SHEET_NAME` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '指标名称',
  `APP_SQL` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '指标SQL',
  `LABEL_PARAMS` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '指标SQL参数',
  PRIMARY KEY (`DATA_SHEET_NAME`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '静态指标' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cjc_label_attr_cfg
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_label_attr_cfg`  (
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
-- Table structure for cjc_label_params
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_label_params`  (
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
CREATE TABLE IF NOT EXISTS `cjc_label_params_ctrl`  (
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
CREATE TABLE IF NOT EXISTS `cjc_label_sat_field`  (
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
-- Table structure for cjc_label_info
-- ----------------------------
CREATE TABLE IF NOT EXISTS `cjc_label_info`  (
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
-- Table structure for benchmark_config
-- ----------------------------
CREATE TABLE IF NOT EXISTS `benchmark_config`  (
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
CREATE TABLE IF NOT EXISTS `benchmark_effective_date`  (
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
CREATE TABLE IF NOT EXISTS `benchmark_scheme`  (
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
-- Table structure for invest_pool_list_log
-- ----------------------------
CREATE TABLE IF NOT EXISTS `invest_pool_list_log`  (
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
-- Table structure for tm_card
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tm_card`  (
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
CREATE TABLE IF NOT EXISTS `tm_card_grp`  (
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
-- Table structure for tmp_importing_customer
-- ----------------------------
CREATE TABLE IF NOT EXISTS `tmp_importing_customer`  (
  `customer_id` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `customer_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`customer_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ============================================================
-- Phase 3B monitoring, fivelevel and threelist (23)
-- ============================================================

-- ----------------------------
-- Table structure for li_isup_indicator
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_isup_indicator`  (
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
CREATE TABLE IF NOT EXISTS `li_isup_indicator_para`  (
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
CREATE TABLE IF NOT EXISTS `li_isup_indicator_para_dtl`  (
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
-- Table structure for li_isup_fix_recode
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_isup_fix_recode`  (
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
-- Table structure for li_isup_rectify
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_isup_rectify`  (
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
CREATE TABLE IF NOT EXISTS `li_isup_rectify_det`  (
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
-- Table structure for li_isup_log
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_isup_log`  (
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
-- Table structure for li_portfolio_indicator
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_portfolio_indicator`  (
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
CREATE TABLE IF NOT EXISTS `li_portfolio_package`  (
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
CREATE TABLE IF NOT EXISTS `li_portfolio_package_dtl`  (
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
CREATE TABLE IF NOT EXISTS `li_ptl_param_pool_config`  (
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
CREATE TABLE IF NOT EXISTS `li_rule_indicator`  (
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
CREATE TABLE IF NOT EXISTS `li_rule_info`  (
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
CREATE TABLE IF NOT EXISTS `li_rule_pool_config`  (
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
-- Table structure for li_individ_condition
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_individ_condition`  (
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
CREATE TABLE IF NOT EXISTS `li_individ_condition_custom`  (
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
CREATE TABLE IF NOT EXISTS `li_individ_condition_line`  (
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
CREATE TABLE IF NOT EXISTS `li_individ_special_stage`  (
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
-- Table structure for li_individ_asset_del
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_individ_asset_del`  (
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
-- Table structure for li_individ_unite
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_individ_unite`  (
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
-- Table structure for li_specific_asset_type
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_specific_asset_type`  (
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
-- Table structure for remind_event_list
-- ----------------------------
CREATE TABLE IF NOT EXISTS `remind_event_list`  (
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
-- Table structure for li_mst_bank_netvalue
-- ----------------------------
CREATE TABLE IF NOT EXISTS `li_mst_bank_netvalue`  (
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
